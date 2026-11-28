package exiledsector.charts.layout.feature;

import exiledsector.charts.table.BuiltInTable;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;
import java.util.Set;

public final class ChartFeatures {

    public static final String PATH = "data/config/exiledSector/atlas_features.csv";
    static final String ID_COLUMN = "id";
    static final List<ChartFeature> BUILT_IN = List.of(RingedGiant.INSTANCE, DebrisRing.INSTANCE, TwinWorlds.INSTANCE, RoguePlanet.INSTANCE);
    private static final Logger LOG = Logger.getLogger(ChartFeatures.class);
    private static final CsvTable<Set<String>> LISTED = new CsvTable<>(PATH, ID_COLUMN, LOG, Set.of(), ChartFeatures::parseTable);

    private ChartFeatures() {
    }

    public static void load() {
        LISTED.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return LISTED.register(rows);
    }

    private static Set<String> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        return Set.copyOf(BuiltInTable.rows(rows, csv, "feature", ChartFeatures::isKnown, (rowCsv, row, id) -> id).keySet());
    }

    public static ChartFeature byId(String id) {
        return id != null && LISTED.get().contains(id) ? built(id) : null;
    }

    public static boolean isKnown(String id) {
        return built(id) != null;
    }

    private static ChartFeature built(String id) {
        return BuiltInTable.find(BUILT_IN, ChartFeature::id, id);
    }

    static void useForTests(Set<String> ids) {
        LISTED.set(Set.copyOf(ids));
    }

    static void resetForTests() {
        LISTED.clear();
    }
}
