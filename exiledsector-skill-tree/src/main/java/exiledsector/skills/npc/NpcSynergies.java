package exiledsector.skills.npc;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class NpcSynergies {

    static final String DATA_PATH = "data/config/exiledSector/npc_synergies.csv";
    private static final String FROM_COLUMN = "from";
    private static final String TO_COLUMN = "to";
    private static final String WEIGHT_COLUMN = "weight";
    private static final Logger LOG = Logger.getLogger(NpcSynergies.class);
    private static final AtomicReference<Map<String, Map<String, Float>>> WEIGHT_BY_TARGET_BY_SOURCE = new AtomicReference<>(Map.of());

    private NpcSynergies() {
    }

    public static void load() {
        ModCsv.load(FROM_COLUMN, DATA_PATH, LOG, NpcSynergies::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        Map<String, Map<String, Float>> weightByTargetBySource = new HashMap<>();
        ModCsv.forEach(rows, (index, row) -> {
            String fromTypeId = ModCsv.text(row, FROM_COLUMN);
            String toTypeId = ModCsv.text(row, TO_COLUMN);
            float weight = CsvRows.numberOrNaN(ModCsv.text(row, WEIGHT_COLUMN));
            if (fromTypeId.isEmpty() || toTypeId.isEmpty() || Float.isNaN(weight) || weight <= 0f) {
                LOG.warn("Ignoring row " + index + " in " + DATA_PATH + ": expected from and to skill type ids and a positive weight");
                return;
            }
            weightByTargetBySource.computeIfAbsent(fromTypeId, key -> new HashMap<>()).put(toTypeId, weight);
        });
        Map<String, Map<String, Float>> frozen = new HashMap<>();
        weightByTargetBySource.forEach((fromTypeId, weightByTarget) -> frozen.put(fromTypeId, Map.copyOf(weightByTarget)));
        WEIGHT_BY_TARGET_BY_SOURCE.set(Map.copyOf(frozen));
    }

    public static void clear() {
        WEIGHT_BY_TARGET_BY_SOURCE.set(Map.of());
    }

    public static Map<String, Float> fedBy(String fromTypeId) {
        return fromTypeId == null ? Map.of() : WEIGHT_BY_TARGET_BY_SOURCE.get().getOrDefault(fromTypeId, Map.of());
    }

    static Map<String, Map<String, Float>> all() {
        return WEIGHT_BY_TARGET_BY_SOURCE.get();
    }
}
