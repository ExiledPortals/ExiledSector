package exiledsector;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;

import static org.mockito.Mockito.when;

public final class TestCsv {

    private TestCsv() {
    }

    public static void serve(SettingsAPI settings, String idColumn, String path, JSONArray rows) {
        try {
            when(settings.getMergedSpreadsheetDataForMod(idColumn, path, ExiledSector.MOD_ID)).thenReturn(rows);
        } catch (IOException | JSONException unreachable) {
            throw new IllegalStateException(unreachable);
        }
    }

    public static void load(String idColumn, String path, JSONArray rows, Runnable loader) {
        try (TestGame game = TestGame.open()) {
            serve(game.settings(), idColumn, path, rows);
            loader.run();
        }
    }
}
