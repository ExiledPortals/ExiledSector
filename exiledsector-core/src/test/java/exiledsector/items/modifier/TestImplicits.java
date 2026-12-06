package exiledsector.items.modifier;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;

public final class TestImplicits {

    private TestImplicits() {
    }

    public static void load(JSONArray sectionRows, JSONArray corruptionRows, JSONArray prototypeRows) {
        try (TestGame game = TestGame.open()) {
            load(game.settings(), sectionRows, corruptionRows, prototypeRows);
        }
    }

    public static void load(SettingsAPI settings, JSONArray sectionRows, JSONArray corruptionRows, JSONArray prototypeRows) {
        TestCsv.serve(settings, "section", ItemImplicits.dataPath(), orEmpty(sectionRows));
        TestCsv.serve(settings, CorruptionImplicitPool.IMPLICIT_COLUMN, ItemImplicits.corruptionDataPath(), orEmpty(corruptionRows));
        TestCsv.serve(settings, PrototypeImplicits.BASE_COLUMN, PrototypeImplicits.dataPath(), orEmpty(prototypeRows));
        ItemImplicits.load();
    }

    public static void loadSections(JSONArray sectionRows) {
        load(sectionRows, null, null);
    }

    private static JSONArray orEmpty(JSONArray rows) {
        return rows == null ? new JSONArray() : rows;
    }
}
