package exiledsector.charts.officer.scar;

import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import org.json.JSONArray;

import java.util.List;

final class ScarFixtures {

    static final HullFacts SHIELDED_WARSHIP = new HullFacts(true, true, false, false, true, false, false, false, false, false);
    static final HullFacts OMNI_CARRIER = new HullFacts(true, false, true, true, false, false, false, false, false, true);
    static final HullFacts UNSHIELDED_WARSHIP = new HullFacts(false, false, false, false, true, false, false, false, false, false);
    static final HullFacts PHASE_SHIP = new HullFacts(false, false, false, false, true, true, false, false, false, false);
    static final HullFacts AUTOMATED_TIMELESS = new HullFacts(true, false, true, false, true, false, false, true, true, false);

    private ScarFixtures() {
    }

    static void loadShipped() throws Exception {
        load(ChartTables.csvRows(ScarTable.PATH));
    }

    static void load(JSONArray rows) {
        TestCsv.load("id", ScarTable.PATH, rows, ScarTable::load);
    }

    static ScarRow row(String id, ScarDetector detector, float threshold, ScarRow.Effect... effects) {
        return new ScarRow(id, detector, threshold, List.of(effects), List.of(), 0);
    }

    static ScarRow fallback() {
        return new ScarRow(ScarTable.FALLBACK_SCAR_ID, null, 0f, List.of(), List.of(), 2);
    }
}
