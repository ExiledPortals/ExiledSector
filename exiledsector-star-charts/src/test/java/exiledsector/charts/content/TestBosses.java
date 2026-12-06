package exiledsector.charts.content;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.table.BuiltInTable;
import exiledsector.data.CsvRows;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public final class TestBosses {

    private TestBosses() {
    }

    public static void use(List<ChartBosses.Definition> definitions, List<ChartBosses.Station> stations) {
        try (TestGame game = TestGame.open()) {
            use(game.settings(), definitions, stations);
        }
    }

    public static void use(SettingsAPI settings, List<ChartBosses.Definition> definitions, List<ChartBosses.Station> stations) {
        try {
            JSONArray bossRows = new JSONArray();
            for (ChartBosses.Definition definition : definitions) {
                bossRows.put(new JSONObject().put(BuiltInTable.ID_COLUMN, definition.type().key()).put("weight", String.valueOf(definition.weight()))
                        .put("min_tier", String.valueOf(definition.minTier())).put("max_tier", String.valueOf(definition.maxTier()))
                        .put("fleet_share", String.valueOf(definition.fleetShare()))
                        .put("excluded_factions", String.join(CsvRows.LIST_SEPARATOR, definition.excludedFactionIds())));
            }
            JSONArray stationRows = new JSONArray();
            for (ChartBosses.Station station : stations) {
                stationRows.put(new JSONObject().put(ChartBosses.VARIANT_COLUMN, station.variantId())
                        .put("factions", String.join(CsvRows.LIST_SEPARATOR, station.factionIds()))
                        .put("min_tier", String.valueOf(station.minTier())).put("max_tier", String.valueOf(station.maxTier()))
                        .put("weight", String.valueOf(station.weight())));
            }
            load(settings, bossRows, stationRows);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void loadShipped() throws IOException, JSONException {
        useRows(ProjectFiles.csvRows(ChartBosses.PATH), ProjectFiles.csvRows(ChartBosses.STATIONS_PATH));
    }

    public static void useRows(JSONArray bossRows, JSONArray stationRows) {
        try (TestGame game = TestGame.open()) {
            load(game.settings(), bossRows, stationRows);
        }
    }

    private static void load(SettingsAPI settings, JSONArray bossRows, JSONArray stationRows) {
        TestCsv.serve(settings, BuiltInTable.ID_COLUMN, ChartBosses.PATH, bossRows);
        TestCsv.serve(settings, ChartBosses.VARIANT_COLUMN, ChartBosses.STATIONS_PATH, stationRows);
        when(settings.doesVariantExist(anyString())).thenReturn(true);
        ChartBosses.load();
    }
}
