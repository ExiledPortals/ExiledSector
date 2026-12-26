package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcJobs;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcTestPlans {

    static final String GAZE = "gaze";
    static final String LINE = "line";
    private static final String ROLE_ROWS = "[{\"role\": \"artillery\", \"focus\": \"long_range:2\"}, {\"role\": \"bastion\", \"focus\": \"tank:2\"},"
            + " {\"role\": \"brawler\", \"focus\": \"close_range:2\"}]";
    private static final String JOB_ROWS = "[{\"job\": \"anchor\", \"burst\": \"0.25\"}, {\"job\": \"line\", \"burst\": \"0.25\"}]";
    private static final String BUILD_ROWS = "["
            + "{\"build\": \"beam_artillery\", \"hulls\": \"cruiser; capital\", \"main\": \"beam\", \"complement\": \"missile\", \"range\": \"long\","
            + " \"role\": \"artillery\", \"job\": \"anchor\", \"pressure\": \"beam\", \"spike\": \"missile\", \"finisher\": \"\"},"
            + "{\"build\": \"ballistic_brawler\", \"hulls\": \"\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"brawler\", \"job\": \"line\","
            + " \"pressure\": \"ballistic\", \"spike\": \"\", \"finisher\": \"ballistic\"},"
            + "{\"build\": \"ballistic_line\", \"main\": \"ballistic\", \"range\": \"mid\", \"role\": \"bastion\", \"job\": \"line\","
            + " \"pressure\": \"ballistic\", \"finisher\": \"ballistic\"}]";
    private static final String PLAN_ROWS = "["
            + "{\"plan\": \"gaze\", \"slot\": \"beam_anchor\", \"share\": \"0.3-0.6\", \"builds\": \"beam_artillery\"},"
            + "{\"plan\": \"gaze\", \"slot\": \"line_holder\", \"share\": \"rest\", \"builds\": \"ballistic_brawler\"},"
            + "{\"plan\": \"line\", \"slot\": \"line\", \"share\": \"rest\", \"builds\": \"ballistic_line\"}]";

    private NpcTestPlans() {
    }

    static void register(SettingsAPI settings) throws JSONException {
        TestCsv.serve(settings, "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
        TestCsv.serve(settings, NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray(JOB_ROWS));
        NpcRoles.load();
        NpcJobs.load();
        requireNoProblems(NpcShipBuilds.register(new JSONArray(BUILD_ROWS)));
        requireNoProblems(NpcBuildPlans.register(new JSONArray(PLAN_ROWS)));
    }

    static NpcShipBuild shipBuild(String buildId, NpcPlanHulls hulls, NpcWeaponFamily mainGroup, Set<NpcWeaponFamily> complementGroups,
                                  NpcPlanRange range) {
        return new NpcShipBuild(buildId, hulls, mainGroup, complementGroups, range, null, null, Set.of(mainGroup), Set.of(), Set.of(), Map.of(),
                Map.of());
    }

    static NpcPlanSlot slot(String slotId, NpcPlanShare share, NpcShipBuild... shipBuilds) {
        return new NpcPlanSlot(slotId, share, List.of(shipBuilds), Map.of(), Map.of(), List.of(), 0f);
    }

    private static void requireNoProblems(List<String> problems) {
        if (!problems.isEmpty()) {
            throw new IllegalStateException(String.join("; ", problems));
        }
    }
}
