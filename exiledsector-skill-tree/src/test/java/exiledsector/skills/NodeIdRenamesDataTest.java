package exiledsector.skills;

import exiledsector.ProjectFiles;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class NodeIdRenamesDataTest {

    private static final Path LEDGER = Path.of("exiledsector-skill-tree/src/test/resources/released_skill_nodes.json");

    @BeforeEach
    void setUp() throws Exception {
        RealSkillData.load();
        NodeReplacements.register(csvRows(NodeReplacements.DATA_PATH));
        NodeReplacements.registerRenames(csvRows(NodeReplacements.NODE_RENAMES_PATH));
        NodeReplacements.registerTypeRenames(csvRows(NodeReplacements.TYPE_RENAMES_PATH));
    }

    @AfterEach
    void tearDown() {
        NodeReplacements.clear();
        RealSkillData.clear();
    }

    private static Map<String, String> pairs(String path) throws Exception {
        JSONArray rows = csvRows(path);
        Map<String, String> pairs = new LinkedHashMap<>();
        for (int i = 0; i < rows.length(); i++) {
            pairs.put(rows.getJSONObject(i).getString("old"), rows.getJSONObject(i).getString("new"));
        }
        return pairs;
    }

    private static List<String> strings(JSONArray array) throws Exception {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            ids.add(array.getString(i));
        }
        return ids;
    }

    @Test
    void everyRenamedNodeIsGoneFromTheTreeAndSavesFindItUnderItsNewIdOrWhatReplacedIt() throws Exception {
        Map<String, String> renames = pairs(NodeReplacements.NODE_RENAMES_PATH);
        List<String> wrong = new ArrayList<>();
        renames.forEach((oldId, newId) -> {
            String currentId = NodeReplacements.current(oldId);
            if (SkillTree.get(oldId) != null || SkillTree.get(currentId) == null || !currentId.equals(NodeReplacements.current(newId))) {
                wrong.add(oldId + " -> " + newId);
            }
        });

        assertFalse(renames.isEmpty());
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyRenamedNodeKeepsItsOldIdRetiredAndTakesNoReleasedOrRetiredId() throws Exception {
        JSONObject ledger = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(LEDGER));
        List<String> released = strings(ledger.getJSONArray("nodes"));
        List<String> retired = strings(ledger.getJSONArray("retired"));
        List<String> wrong = new ArrayList<>();
        pairs(NodeReplacements.NODE_RENAMES_PATH).forEach((oldId, newId) -> {
            boolean replacedSince = retired.contains(newId) && !newId.equals(NodeReplacements.current(newId));
            if (!retired.contains(oldId) || (!replacedSince && (retired.contains(newId) || !released.contains(newId)))) {
                wrong.add(oldId + " -> " + newId);
            }
        });

        assertEquals(List.of(), wrong);
    }

    @Test
    void everyRenamedTypeIsGoneAndSavedOptionsFindItUnderItsNewId() throws Exception {
        Map<String, String> renames = pairs(NodeReplacements.TYPE_RENAMES_PATH);
        List<String> wrong = new ArrayList<>();
        renames.forEach((oldId, newId) -> {
            if (SkillTree.getType(oldId) != null || SkillTree.getType(newId) == null || !newId.equals(NodeReplacements.currentTypeId(oldId))) {
                wrong.add(oldId + " -> " + newId);
            }
        });

        assertFalse(renames.isEmpty());
        assertEquals(List.of(), wrong);
    }

    @Test
    void oldAffinityOptionsReadBackAsTheRenamedAffinities() {
        assertEquals("low_tech_affinity", NodeReplacements.currentTypeId("affinity_low_tech"));
        assertEquals("high_tech_affinity", NodeReplacements.currentTypeId("affinity_high_tech"));
        assertEquals("midline_affinity", NodeReplacements.currentTypeId("affinity_midline"));
        assertEquals("ballistic_weapon_damage", NodeReplacements.currentTypeId("ballistic_damage"));
        assertEquals("non_beam_energy_weapon_damage", NodeReplacements.currentTypeId("non_beam_energy_damage"));
    }
}
