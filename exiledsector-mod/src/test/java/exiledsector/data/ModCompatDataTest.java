package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.compat.LostSectorCompat;
import exiledsector.compat.NightcrossCompat;
import exiledsector.skills.hullmod.HullModConflicts;
import exiledsector.skills.npc.build.RealSkillData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModCompatDataTest {

    private static final String NIGHTCROSS_HULL_MOD_PREFIX = "na_";
    private static final String LOST_SECTOR_HULL_MOD_PREFIX = "nskr_";
    private static final List<String> HULL_MOD_LISTS = List.of("exclusiveHullMods", "phantomHullMods");

    @Test
    void theNightcrossSelfCheckWatchesExactlyTheHullModsTheNodesUse() throws Exception {
        Set<String> nightcrossHullModsInUse = new TreeSet<>();
        for (String hullModId : hullModsTheNodesUse()) {
            if (hullModId.startsWith(NIGHTCROSS_HULL_MOD_PREFIX) || NightcrossCompat.REQUIRED_HULL_MOD_IDS.contains(hullModId)) {
                nightcrossHullModsInUse.add(hullModId);
            }
        }

        assertEquals(new TreeSet<>(NightcrossCompat.REQUIRED_HULL_MOD_IDS), nightcrossHullModsInUse);
    }

    @Test
    void everyLostSectorHullModANodeStandsInForIsInTheSelfCheck() throws Exception {
        JSONArray types = skillTypes();
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < types.length(); index++) {
            JSONObject type = types.getJSONObject(index);
            for (String hullModId : strings(type.optJSONArray("phantomHullMods"))) {
                if (hullModId.startsWith(LOST_SECTOR_HULL_MOD_PREFIX) && !LostSectorCompat.REQUIRED_HULL_MOD_IDS.contains(hullModId)) {
                    violations.add(type.getString("id") + " -> " + hullModId);
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    private static Set<String> hullModsTheNodesUse() throws IOException, JSONException {
        Set<String> hullModIds = new TreeSet<>();
        JSONArray types = skillTypes();
        for (int index = 0; index < types.length(); index++) {
            JSONObject type = types.getJSONObject(index);
            for (String list : HULL_MOD_LISTS) {
                hullModIds.addAll(strings(type.optJSONArray(list)));
            }
            JSONArray unlocks = type.optJSONArray("unlockConditions");
            for (int unlockIndex = 0; unlocks != null && unlockIndex < unlocks.length(); unlockIndex++) {
                JSONObject unlock = unlocks.getJSONObject(unlockIndex);
                if ("hullmod".equals(unlock.optString("category"))) {
                    hullModIds.add(unlock.getString("id"));
                }
            }
        }
        JSONArray conflictRows = RealSkillData.conflictRows(ProjectFiles.projectRoot());
        for (int index = 0; index < conflictRows.length(); index++) {
            JSONObject row = conflictRows.getJSONObject(index);
            hullModIds.add(row.getString(HullModConflicts.HULL_MOD_COLUMN));
            hullModIds.addAll(CsvRows.entries(row.getString(HullModConflicts.CONFLICTS_COLUMN)));
        }
        return hullModIds;
    }

    private static JSONArray skillTypes() throws IOException, JSONException {
        return ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)).getJSONArray("skillTypes");
    }

    private static List<String> strings(JSONArray array) throws JSONException {
        List<String> values = new ArrayList<>();
        for (int index = 0; array != null && index < array.length(); index++) {
            values.add(array.getString(index));
        }
        return values;
    }
}
