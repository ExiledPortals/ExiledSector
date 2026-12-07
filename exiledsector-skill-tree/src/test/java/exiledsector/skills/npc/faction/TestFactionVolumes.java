package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import org.json.JSONArray;

public final class TestFactionVolumes {

    private TestFactionVolumes() {
    }

    public static void load(SettingsAPI settings, JSONArray rows) {
        TestCsv.serve(settings, "faction", NpcFactionVolumes.DATA_PATH, rows);
        NpcFactionVolumes.load();
    }

    public static void load(JSONArray rows) {
        TestCsv.load("faction", NpcFactionVolumes.DATA_PATH, rows, NpcFactionVolumes::load);
    }
}
