package exiledsector.charts.atlas.territory;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.charts.ChartTables;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TerritoryExclusionsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void theShippedListKeepsFactionsWithoutTerritoryOffTheBoard() throws Exception {
        JSONArray shippedRows = ChartTables.csvRows(TerritoryExclusions.PATH);

        when(game.settings().getMergedSpreadsheetDataForMod(TerritoryExclusions.FACTION_COLUMN, TerritoryExclusions.PATH, "exiledSector"))
                .thenReturn(shippedRows);
        TerritoryExclusions.load();
        assertTrue(TerritoryExclusions.excludes("remnant"));
        assertTrue(TerritoryExclusions.excludes(null));
        assertFalse(TerritoryExclusions.excludes("hegemony"));
    }

    @Test
    void aMissingOldListExcludesNothing() throws Exception {
        assertEquals(Set.of(), TerritoryExclusions.factionIds(null));
    }

    @Test
    void loadingJoinsTheNewListWithFactionsModsStillMergeIntoTheOldOne() throws Exception {
        SettingsAPI settings = game.settings();
        when(settings.getMergedSpreadsheetDataForMod(TerritoryExclusions.FACTION_COLUMN, TerritoryExclusions.PATH, "exiledSector"))
                .thenReturn(rows("remnant"));
        when(settings.getMergedSpreadsheetDataForMod(TerritoryExclusions.FACTION_COLUMN, TerritoryExclusions.OLD_PATH, "exiledSector"))
                .thenReturn(rows("some_mod_faction"));

        TerritoryExclusions.load();

        assertTrue(TerritoryExclusions.excludes("remnant"));
        assertTrue(TerritoryExclusions.excludes("some_mod_faction"));
        assertFalse(TerritoryExclusions.excludes("hegemony"));
    }

    private static JSONArray rows(String factionId) throws Exception {
        return new JSONArray().put(new JSONObject().put(TerritoryExclusions.FACTION_COLUMN, factionId));
    }
}
