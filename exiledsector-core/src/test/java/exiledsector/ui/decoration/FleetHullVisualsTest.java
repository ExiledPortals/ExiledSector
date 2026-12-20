package exiledsector.ui.decoration;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class FleetHullVisualsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void skinsShareOneReadOfTheirBaseHullFile() throws Exception {
        SettingsAPI settings = game.settings();
        when(settings.loadJSON("data/hulls/visuals_test_base.ship")).thenReturn(new JSONObject("{\"center\":[12,34]}"));
        when(settings.loadJSON("data/hulls/visuals_test_skin_a.ship")).thenThrow(new IOException("no file"));
        when(settings.loadJSON("data/hulls/visuals_test_skin_b.ship")).thenThrow(new IOException("no file"));

        FleetHullVisuals base = FleetHullVisuals.of(hull("visuals_test_base", "visuals_test_base"));
        FleetHullVisuals skinA = FleetHullVisuals.of(hull("visuals_test_skin_a", "visuals_test_base"));
        FleetHullVisuals skinB = FleetHullVisuals.of(hull("visuals_test_skin_b", "visuals_test_base"));

        assertEquals(12f, base.centerX());
        assertEquals(34f, skinA.centerY());
        assertEquals(12f, skinB.centerX());
        verify(settings, times(1)).loadJSON("data/hulls/visuals_test_base.ship");
        verify(settings, times(1)).loadJSON("data/hulls/visuals_test_skin_a.ship");
        verify(settings, times(1)).loadJSON("data/hulls/visuals_test_skin_b.ship");
    }

    private static ShipHullSpecAPI hull(String hullId, String baseHullId) {
        return TestHullSpec.hullSpec(hullId).baseHullId(baseHullId).build();
    }

    @Test
    void aHullIsReadFromTheFileTheGameLoadedItFromEvenWhenItsNameDiffers() throws Exception {
        when(game.settings().loadJSON("data/hulls/visuals_test_renamed_file.ship")).thenReturn(new JSONObject("{\"center\":[56,78]}"));
        FiledHullSpec hull = mock(FiledHullSpec.class);
        when(hull.getHullId()).thenReturn("visuals_test_renamed");
        when(hull.getBaseHullId()).thenReturn("visuals_test_renamed");
        when(hull.getShipFilePath()).thenReturn("data\\hulls\\visuals_test_renamed_file.ship");

        FleetHullVisuals visuals = FleetHullVisuals.of(hull);

        assertEquals(56f, visuals.centerX());
        assertEquals(78f, visuals.centerY());
    }

    public abstract static class FiledHullSpec implements ShipHullSpecAPI {

        public abstract String getShipFilePath();
    }
}
