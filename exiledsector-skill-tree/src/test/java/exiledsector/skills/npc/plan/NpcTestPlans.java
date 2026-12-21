package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcJobs;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

final class NpcTestPlans {

    static final String GAZE = "gaze";
    static final String HEGEMONY_DEFAULT = "hegemony_default";
    private static final String ROLE_ROWS = "[{\"role\": \"artillery\", \"focus\": \"long_range:2\"}, {\"role\": \"bastion\", \"focus\": \"tank:2\"},"
            + " {\"role\": \"brawler\", \"focus\": \"close_range:2\"}]";
    private static final String JOB_ROWS = "[{\"job\": \"anchor\", \"burst\": \"0.25\"}, {\"job\": \"line\", \"burst\": \"0.25\"}]";
    private static final String PLAN_ROWS = "["
            + "{\"plan\": \"gaze\", \"slot\": \"beam_anchor\", \"hulls\": \"cruiser; capital\", \"share\": \"0.3-0.6\", \"main\": \"beam\","
            + " \"complement\": \"missile\", \"range\": \"long\", \"role\": \"artillery\", \"job\": \"anchor\", \"pressure\": \"beam\","
            + " \"spike\": \"missile\", \"finisher\": \"\", \"safety_overrides\": \"\", \"converted_hangar\": \"\"},"
            + "{\"plan\": \"gaze\", \"slot\": \"line_holder\", \"hulls\": \"\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\","
            + " \"role\": \"brawler\", \"job\": \"line\", \"pressure\": \"ballistic\", \"spike\": \"\", \"finisher\": \"ballistic\","
            + " \"safety_overrides\": \"1\"},"
            + "{\"plan\": \"hegemony_default\", \"slot\": \"line\", \"share\": \"rest\", \"main\": \"ballistic\", \"range\": \"mid\","
            + " \"role\": \"bastion\", \"job\": \"line\", \"pressure\": \"ballistic\", \"finisher\": \"ballistic\"}]";

    private NpcTestPlans() {
    }

    static void register(SettingsAPI settings) throws JSONException {
        TestCsv.serve(settings, "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
        TestCsv.serve(settings, NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, new JSONArray(JOB_ROWS));
        NpcRoles.load();
        NpcJobs.load();
        List<String> problems = NpcBuildPlans.register(new JSONArray(PLAN_ROWS));
        if (!problems.isEmpty()) {
            throw new IllegalStateException(String.join("; ", problems));
        }
    }
}
