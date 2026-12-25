package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.hullmod.HullModConflicts;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullModConflictDataTest {

    private static final String KNOWN_HULL_MODS_PATH = "exiledsector-core/src/test/resources/i18n/hullmod_names.csv";
    private static final String HEAVY_ARMOR_HULL_MOD = "heavyarmor";
    private static final String HEAVY_ARMOR_NODE = "heavy_armor";

    private static Map<String, JSONObject> typesById;
    private static HullModConflicts conflicts;
    private static JSONArray conflictRows;

    @BeforeAll
    static void loadTypesAndConflicts() throws Exception {
        typesById = new TreeMap<>();
        JSONArray types = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)).getJSONArray("skillTypes");
        for (int index = 0; index < types.length(); index++) {
            typesById.put(types.getJSONObject(index).getString("id"), types.getJSONObject(index));
        }
        conflictRows = RealSkillData.conflictRows(ProjectFiles.projectRoot());
        conflicts = HullModConflicts.fromRows(conflictRows);
    }

    private static Set<String> strings(JSONObject type, String key) throws Exception {
        Set<String> values = new LinkedHashSet<>();
        JSONArray array = type.optJSONArray(key);
        for (int index = 0; array != null && index < array.length(); index++) {
            values.add(array.getString(index));
        }
        return values;
    }

    private static Set<String> standInHullMods(JSONObject type) throws Exception {
        Set<String> standIns = new LinkedHashSet<>(strings(type, "phantomHullMods"));
        if (type.has("vanillaHullMod")) {
            standIns.add(type.getString("vanillaHullMod"));
        }
        return standIns;
    }

    private static Set<String> excludedHullMods(JSONObject type) throws Exception {
        Set<String> excluded = new LinkedHashSet<>(strings(type, "exclusiveHullMods"));
        Set<String> standIns = standInHullMods(type);
        excluded.addAll(conflicts.conflictsOfAny(standIns.isEmpty() ? excluded : standIns));
        return excluded;
    }

    private static Set<String> ownHullMods(JSONObject type) throws Exception {
        Set<String> own = standInHullMods(type);
        for (JSONObject unlock : unlockConditions(type)) {
            if ("blueprint".equals(unlock.optString("type")) && "hullmod".equals(unlock.optString("category"))) {
                own.add(unlock.getString("id"));
            }
        }
        if (strings(type, "exclusiveHullMods").contains(type.getString("id"))) {
            own.add(type.getString("id"));
        }
        return own;
    }

    private static List<JSONObject> unlockConditions(JSONObject type) throws Exception {
        List<JSONObject> conditions = new ArrayList<>();
        JSONArray array = type.optJSONArray("unlockConditions");
        for (int index = 0; array != null && index < array.length(); index++) {
            conditions.add(array.getJSONObject(index));
        }
        return conditions;
    }

    private static boolean excludesAny(JSONObject type, Set<String> hullMods) throws Exception {
        Set<String> exclusive = excludedHullMods(type);
        return hullMods.stream().anyMatch(exclusive::contains);
    }

    @Test
    void aNodeExclusiveWithAnotherNodeIsAlsoExclusiveWithThatNodesOwnHullMod() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            Set<String> exclusiveHullMods = excludedHullMods(type);
            for (String otherId : strings(type, "exclusiveSkillTypes")) {
                JSONObject other = typesById.get(otherId);
                if (other == null) {
                    violations.add(type.getString("id") + " excludes unknown node " + otherId);
                    continue;
                }
                for (String hullMod : ownHullMods(other)) {
                    if (!exclusiveHullMods.contains(hullMod)) {
                        violations.add(type.getString("id") + " excludes node " + otherId + " but not its hull mod " + hullMod);
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void noNodeListsItsOwnPhantomOrPassthroughHullModAsExclusive() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            for (String hullMod : standInHullMods(type)) {
                if (strings(type, "exclusiveHullMods").contains(hullMod)) {
                    violations.add(type.getString("id") + " lists its own hull mod " + hullMod);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void noExplicitNodeExclusionIsAlreadyImpliedByTheHullModLists() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            for (String otherId : strings(type, "exclusiveSkillTypes")) {
                JSONObject other = typesById.get(otherId);
                if (other != null && (excludesAny(type, standInHullMods(other)) || excludesAny(other, standInHullMods(type)))) {
                    violations.add(type.getString("id") + " lists node " + otherId + ", which its hull mod lists already exclude");
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void aNodeThatPlacesAHullModKeepsItsHullModConflictsInTheConflictTable() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            if (!standInHullMods(type).isEmpty() && !strings(type, "exclusiveHullMods").isEmpty()) {
                violations.add(type.getString("id") + " lists " + strings(type, "exclusiveHullMods") + "; move them to " + HullModConflicts.DATA_PATH);
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyConflictRowNamesAHullModANodePlacesOrStandsInFor() throws Exception {
        Set<String> nodeHullMods = new HashSet<>();
        for (JSONObject type : typesById.values()) {
            Set<String> standIns = standInHullMods(type);
            nodeHullMods.addAll(standIns.isEmpty() ? strings(type, "exclusiveHullMods") : standIns);
        }
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < conflictRows.length(); index++) {
            JSONObject row = conflictRows.getJSONObject(index);
            String hullMod = row.getString(HullModConflicts.HULL_MOD_COLUMN);
            for (String conflict : CsvRows.entries(row.getString(HullModConflicts.CONFLICTS_COLUMN))) {
                if (!nodeHullMods.contains(hullMod) && !nodeHullMods.contains(conflict)) {
                    violations.add("no node places either hull mod of " + hullMod + " / " + conflict);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyConflictIsListedOnceAndEveryRowSaysWhichModItIsFor() throws Exception {
        Set<String> pairs = new HashSet<>();
        Set<String> hullModsWithARow = new HashSet<>();
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < conflictRows.length(); index++) {
            JSONObject row = conflictRows.getJSONObject(index);
            String hullMod = row.getString(HullModConflicts.HULL_MOD_COLUMN);
            if (!hullModsWithARow.add(hullMod)) {
                violations.add(hullMod + " has several rows; the game keeps only one");
            }
            List<String> rowConflicts = CsvRows.entries(row.getString(HullModConflicts.CONFLICTS_COLUMN));
            if (rowConflicts.isEmpty() || row.optString("notes").isBlank()) {
                violations.add(hullMod + " needs conflicts and notes");
            }
            for (String conflict : rowConflicts) {
                String pair = hullMod.compareTo(conflict) < 0 ? hullMod + " / " + conflict : conflict + " / " + hullMod;
                if (hullMod.equals(conflict) || !pairs.add(pair)) {
                    violations.add("listed twice or with itself: " + pair);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyVanillaHullModHasExactlyOneNodeAndEveryNodeStandsInForAtMostOneHullMod() throws Exception {
        Map<String, List<String>> nodesByHullMod = new TreeMap<>();
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            Set<String> standIns = standInHullMods(type);
            if (standIns.size() > 1) {
                violations.add("node " + type.getString("id") + " stands in for several hull mods: " + standIns);
            }
            for (String hullMod : standIns) {
                nodesByHullMod.computeIfAbsent(hullMod, id -> new ArrayList<>()).add(type.getString("id"));
            }
        }
        nodesByHullMod.forEach((hullMod, nodes) -> {
            if (nodes.size() > 1) {
                violations.add("hull mod " + hullMod + " has several nodes: " + nodes);
            }
        });
        assertEquals(List.of(), violations);
    }

    @Test
    void npcBuildsConvertTheHeavyArmorHullModOnlyIntoTheHeavyArmorNode() throws Exception {
        RealSkillData.load();
        List<String> standIns = SkillTree.getAllTypes().values().stream()
                .filter(type -> HEAVY_ARMOR_HULL_MOD.equals(type.getEquivalentHullModId()))
                .map(SkillType::getId)
                .toList();

        assertEquals(List.of(HEAVY_ARMOR_NODE), standIns);
    }

    @Test
    void everyHullModBlueprintNamesAKnownHullMod() throws Exception {
        Set<String> knownHullMods = new HashSet<>();
        Files.readAllLines(ProjectFiles.projectRoot().resolve(KNOWN_HULL_MODS_PATH), StandardCharsets.UTF_8).stream().skip(1)
                .map(line -> line.split(",", 2)[0].trim()).forEach(knownHullMods::add);
        List<String> violations = new ArrayList<>();
        for (JSONObject type : typesById.values()) {
            for (JSONObject unlock : unlockConditions(type)) {
                if ("blueprint".equals(unlock.optString("type")) && "hullmod".equals(unlock.optString("category"))
                        && !knownHullMods.contains(unlock.getString("id"))) {
                    violations.add(type.getString("id") + " unlocks on " + unlock.getString("id") + ", which is not in " + KNOWN_HULL_MODS_PATH);
                }
            }
        }
        assertEquals(List.of(), violations);
    }
}
