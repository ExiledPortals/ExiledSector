package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.HullModConflicts;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullModConflictDataTest {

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
}
