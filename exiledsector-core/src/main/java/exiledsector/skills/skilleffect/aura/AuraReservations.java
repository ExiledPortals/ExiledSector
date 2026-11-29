package exiledsector.skills.skilleffect.aura;

import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class AuraReservations {

    static final String DATA_FILE = "aura_reservation.csv";
    static final String AURA_COLUMN = "aura";
    static final String PERCENT_COLUMN = "percent";
    private static final Logger LOG = Logger.getLogger(AuraReservations.class);
    private static final CsvTable<Map<Aura, Float>> PERCENTS = new CsvTable<>(dataPath(), AURA_COLUMN, LOG, Map.of(),
            AuraReservations::parseTable);

    private AuraReservations() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static void load() {
        PERCENTS.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return PERCENTS.register(rows);
    }

    public static void clear() {
        PERCENTS.clear();
    }

    public static float percentOf(Aura aura) {
        return PERCENTS.get().getOrDefault(aura, 0f);
    }

    private static Map<Aura, Float> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<Aura, Float> percents = new EnumMap<>(Aura.class);
        CsvRows.forEachIdRow(rows, AURA_COLUMN, (auraId, row) -> {
            Aura aura = Aura.byId(auraId);
            if (aura == null) {
                csv.skipRow(auraId, "no aura has this id");
                return;
            }
            if (!aura.reserves()) {
                csv.skipRow(auraId, "this aura matches a hullmod and never reserves flux");
                return;
            }
            float percent = csv.number(row, PERCENT_COLUMN, 0f, auraId);
            if (percent < 0f) {
                csv.problem(auraId, PERCENT_COLUMN, percent + " (needs 0 or more)");
                return;
            }
            percents.put(aura, percent);
        });
        return Map.copyOf(percents);
    }
}
