package exiledsector.skills.npc.level;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import org.json.JSONArray;

public final class TestFleetRules {

    private TestFleetRules() {
    }

    public static void load(SettingsAPI settings, JSONArray rows) {
        TestCsv.serve(settings, "id", NpcFleetRules.DATA_PATH, rows);
        NpcFleetRules.load();
    }
}
