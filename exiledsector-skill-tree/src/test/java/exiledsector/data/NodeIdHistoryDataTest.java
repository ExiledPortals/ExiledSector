package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.shiptree.NodeReplacements;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NodeIdHistoryDataTest {

    private static final Path LEDGER = Path.of("exiledsector-skill-tree/src/test/resources/released_skill_nodes.json");
    private static final String REPLACEMENTS_PATH = "data/config/exiledSector/node_replacements.csv";
    private static final String NODE_RENAMES_PATH = "data/config/exiledSector/node_id_renames.csv";
    private static final String TYPE_RENAMES_PATH = "data/config/exiledSector/type_id_renames.csv";

    @BeforeEach
    void loadTreeAndRenames() throws Exception {
        RealSkillData.load();
        NodeReplacements.register(csvRows(REPLACEMENTS_PATH));
        NodeReplacements.registerRenames(csvRows(NODE_RENAMES_PATH));
        NodeReplacements.registerTypeRenames(csvRows(TYPE_RENAMES_PATH));
    }

    private static List<String> ledger(String key) throws Exception {
        JSONArray array = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(LEDGER)).getJSONArray(key);
        List<String> ids = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            ids.add(array.getString(index));
        }
        return ids;
    }

    private static Map<String, String> pairs(String path) throws Exception {
        JSONArray rows = csvRows(path);
        Map<String, String> pairs = new LinkedHashMap<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            pairs.put(row.getString("old"), row.getString("new"));
        }
        return pairs;
    }

    @Test
    void everyNodeThatShippedInAReleaseIsStillInTheTree() throws Exception {
        List<String> released = ledger("nodes");
        List<String> violations = new ArrayList<>();
        if (released.isEmpty()) {
            violations.add(LEDGER + " lists no released nodes");
        }
        released.stream().filter(id -> SkillTree.get(id) == null).forEach(violations::add);

        assertEquals(List.of(), violations, "These node ids shipped in a release but are no longer in " + RealSkillData.TREE_FILE
                + ". Loading a save drops them from every ship, refunding free allocations and OP but not item costs."
                + " If that is intended, remove them from " + LEDGER + ".");
    }

    @Test
    void noRetiredNodeIdIsBackInTheTreeOrTheLedger() throws Exception {
        List<String> retired = ledger("retired");
        List<String> released = ledger("nodes");
        List<String> violations = new ArrayList<>();
        if (retired.isEmpty()) {
            violations.add(LEDGER + " lists no retired nodes");
        }
        retired.stream().filter(id -> SkillTree.get(id) != null || released.contains(id)).forEach(violations::add);

        assertEquals(List.of(), violations, "These node ids are retired in " + LEDGER + " but are in the tree again."
                + " An old save holding the retired node would then look already current, so pick another id.");
    }

    @Test
    void everyStartingRootThatShippedInAReleaseIsStillARoot() throws Exception {
        List<String> violations = ledger("roots").stream()
                .filter(id -> SkillTree.get(id) == null || SkillTree.get(id).getType().getTier() != SkillTier.ROOT)
                .toList();

        assertEquals(List.of(), violations, "These starting roots shipped in a release but are gone or no longer ROOT tier."
                + " Loading a save resets the whole tree of every ship that started on them."
                + " If that is intended, remove them from the roots list in " + LEDGER + ".");
    }

    @Test
    void everyRenamedNodeIsGoneFromTheTreeAndSavesFindItUnderItsNewIdOrWhatReplacedIt() throws Exception {
        Map<String, String> renames = pairs(NODE_RENAMES_PATH);
        List<String> violations = new ArrayList<>();
        if (renames.isEmpty()) {
            violations.add(NODE_RENAMES_PATH + " has no rows");
        }
        renames.forEach((oldId, newId) -> {
            String currentId = NodeReplacements.current(oldId);
            if (SkillTree.get(oldId) != null || SkillTree.get(currentId) == null || !currentId.equals(NodeReplacements.current(newId))) {
                violations.add(oldId + " -> " + newId);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void everyRenamedNodeKeepsItsOldIdRetiredAndTakesNoReleasedOrRetiredId() throws Exception {
        List<String> released = ledger("nodes");
        List<String> retired = ledger("retired");
        List<String> violations = new ArrayList<>();
        pairs(NODE_RENAMES_PATH).forEach((oldId, newId) -> {
            boolean replacedSince = retired.contains(newId) && !newId.equals(NodeReplacements.current(newId));
            if (!retired.contains(oldId) || (!replacedSince && (retired.contains(newId) || !released.contains(newId)))) {
                violations.add(oldId + " -> " + newId);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void everyRenamedTypeIsGoneAndSavedOptionsFindItUnderItsNewId() throws Exception {
        Map<String, String> renames = pairs(TYPE_RENAMES_PATH);
        List<String> violations = new ArrayList<>();
        if (renames.isEmpty()) {
            violations.add(TYPE_RENAMES_PATH + " has no rows");
        }
        renames.forEach((oldId, newId) -> {
            if (SkillTree.getType(oldId) != null || SkillTree.getType(newId) == null || !newId.equals(NodeReplacements.currentTypeId(oldId))) {
                violations.add(oldId + " -> " + newId);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void everyReplacementPointsFromAGoneNodeToOneThatExists() throws Exception {
        Map<String, String> replacements = pairs(REPLACEMENTS_PATH);
        List<String> violations = new ArrayList<>();
        if (replacements.isEmpty()) {
            violations.add(REPLACEMENTS_PATH + " has no rows");
        }
        replacements.forEach((oldId, newId) -> {
            if (SkillTree.get(oldId) != null) {
                violations.add(oldId + " is still in the tree");
            } else if (SkillTree.get(NodeReplacements.current(oldId)) == null) {
                violations.add(oldId + " -> " + newId + " leads to no node in the tree");
            }
        });
        assertEquals(List.of(), violations);
    }
}
