package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.ChartIds;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SectorAnomalyHost {

    public static final String HOST_TAG = ChartIds.PREFIX + "sector_host";
    public static final int TIER = 1;
    static final String ANOMALY_IDS_KEY = "$exiledSector_sectorAnomalyIds";
    static final String STATE_KEY = "$exiledSector_sectorAnomalyState";

    private SectorAnomalyHost() {
    }

    public static String anomalyTag(String anomalyId) {
        return ChartIds.SECTOR_ANOMALY_TAG + "_" + anomalyId;
    }

    public static void tagEntity(SectorEntityToken entity, String anomalyId) {
        entity.addTag(ChartIds.SECTOR_ANOMALY_TAG);
        entity.addTag(anomalyTag(anomalyId));
    }

    public static boolean isHost(LocationAPI location) {
        return location instanceof StarSystemAPI system && system.hasTag(HOST_TAG);
    }

    public static List<String> anomalyIds(StarSystemAPI system) {
        List<String> stored = system == null ? null : storedIds(system.getMemoryWithoutUpdate(), false);
        return stored == null ? List.of() : List.copyOf(stored);
    }

    public static boolean hosts(StarSystemAPI system, String anomalyId) {
        return anomalyIds(system).contains(anomalyId);
    }

    public static void addAnomaly(StarSystemAPI system, String anomalyId) {
        List<String> stored = storedIds(system.getMemoryWithoutUpdate(), true);
        if (!stored.contains(anomalyId)) {
            stored.add(anomalyId);
        }
        system.addTag(HOST_TAG);
    }

    public static void removeAnomaly(StarSystemAPI system, String anomalyId) {
        MemoryAPI memory = system.getMemoryWithoutUpdate();
        List<String> stored = storedIds(memory, false);
        if (stored != null) {
            stored.remove(anomalyId);
        }
        Map<String, String> state = storedState(memory, false);
        if (state != null) {
            String prefix = anomalyId + AnomalyState.FIELD_SEPARATOR;
            state.keySet().removeIf(key -> key.startsWith(prefix));
        }
        if (stored == null || stored.isEmpty()) {
            memory.unset(ANOMALY_IDS_KEY);
            memory.unset(STATE_KEY);
            system.removeTag(HOST_TAG);
        }
    }

    public static AnomalyState state(StarSystemAPI system, String anomalyId) {
        if (system == null) {
            return AnomalyState.of(null, anomalyId);
        }
        MemoryAPI memory = system.getMemoryWithoutUpdate();
        return AnomalyState.backedBy(anomalyId, key -> {
            Map<String, String> state = storedState(memory, false);
            return state == null ? null : state.get(key);
        }, (key, value) -> {
            if (value == null || value.isEmpty()) {
                Map<String, String> state = storedState(memory, false);
                if (state != null) {
                    state.remove(key);
                }
            } else {
                storedState(memory, true).put(key, value);
            }
        });
    }

    public static void recordAll(StarSystemAPI system, Map<String, String> fields) {
        if (!fields.isEmpty()) {
            storedState(system.getMemoryWithoutUpdate(), true).putAll(fields);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> storedIds(MemoryAPI memory, boolean create) {
        if (memory.get(ANOMALY_IDS_KEY) instanceof List<?> stored) {
            return (List<String>) stored;
        }
        if (!create) {
            return null;
        }
        List<String> created = new ArrayList<>();
        memory.set(ANOMALY_IDS_KEY, created);
        return created;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> storedState(MemoryAPI memory, boolean create) {
        if (memory.get(STATE_KEY) instanceof Map<?, ?> stored) {
            return (Map<String, String>) stored;
        }
        if (!create) {
            return null;
        }
        Map<String, String> created = new LinkedHashMap<>();
        memory.set(STATE_KEY, created);
        return created;
    }
}
