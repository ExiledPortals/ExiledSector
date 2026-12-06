package exiledsector.charts.loot;

import com.fs.starfarer.api.SettingsAPI;
import exiledsector.TestCsv;
import org.json.JSONArray;

public final class TestChartDrops {

    private TestChartDrops() {
    }

    public static void use(JSONArray rows) {
        TestCsv.load(ChartDropRules.SOURCE_COLUMN, ChartDropRules.PATH, rows, ChartDropRules::load);
    }

    public static void use(SettingsAPI settings, JSONArray rows) {
        TestCsv.serve(settings, ChartDropRules.SOURCE_COLUMN, ChartDropRules.PATH, rows);
        ChartDropRules.load();
    }
}
