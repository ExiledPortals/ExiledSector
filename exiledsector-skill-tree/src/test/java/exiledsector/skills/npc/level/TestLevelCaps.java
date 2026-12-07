package exiledsector.skills.npc.level;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import org.json.JSONArray;

public final class TestLevelCaps {

    private TestLevelCaps() {
    }

    public static void load(SettingsAPI settings, JSONArray rows) {
        TestCsv.serve(settings, "id", NpcLevelCaps.DATA_PATH, rows);
        NpcLevelCaps.load();
    }
}
