package exiledsector.skills.npc.elite;

import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NpcEliteAuraTable {

    public static final String DATA_PATH = ExiledSector.configPath("npc_elite_auras.csv");
    public static final String SOURCE_COLUMN = "source";
    public static final String DEFAULT_SOURCE = "default";
    static final String AURAS_COLUMN = "auras";
    static final float ELITE_PLAN_LEAN = 3f;
    private static final Logger LOG = Logger.getLogger(NpcEliteAuraTable.class);
    private static final CsvTable<Map<String, Map<String, Float>>> WEIGHTS_BY_SOURCE = new CsvTable<>(DATA_PATH, SOURCE_COLUMN, LOG, Map.of(),
            NpcEliteAuraTable::parseTable);

    private NpcEliteAuraTable() {
    }

    public static void load() {
        WEIGHTS_BY_SOURCE.load();
    }

    static List<String> register(JSONArray rows) throws JSONException {
        return WEIGHTS_BY_SOURCE.register(rows);
    }

    public static Map<String, Float> weightsFor(String doctrineRoleId, String elitePlanId) {
        Map<String, Map<String, Float>> weightsBySource = WEIGHTS_BY_SOURCE.get();
        Map<String, Float> doctrineWeights = doctrineRoleId == null ? null : weightsBySource.get(doctrineRoleId);
        Map<String, Float> combined = new LinkedHashMap<>(doctrineWeights != null ? doctrineWeights
                : weightsBySource.getOrDefault(DEFAULT_SOURCE, Map.of()));
        Map<String, Float> elitePlanWeights = elitePlanId == null ? Map.of() : weightsBySource.getOrDefault(elitePlanId, Map.of());
        elitePlanWeights.forEach((hullItemId, weight) -> combined.merge(hullItemId, weight * ELITE_PLAN_LEAN, Float::sum));
        return combined;
    }

    private static Map<String, Map<String, Float>> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Set<String> roleIds = NpcRoles.all().stream().map(NpcRole::id).collect(Collectors.toSet());
        Set<String> elitePlanIds = NpcElitePlans.all().stream().map(NpcElitePlan::id).collect(Collectors.toSet());
        Map<String, Map<String, Float>> weightsBySource = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, SOURCE_COLUMN, (sourceId, row) -> {
            if (!DEFAULT_SOURCE.equals(sourceId) && !roleIds.contains(sourceId) && !elitePlanIds.contains(sourceId)) {
                csv.skipRow(sourceId, "it is not default, a doctrine role or an elite plan");
                return;
            }
            Map<String, Float> auraWeights = csv.weights(row, AURAS_COLUMN, sourceId, null);
            if (auraWeights.isEmpty()) {
                csv.skipRow(sourceId, "it names no aura hull items");
                return;
            }
            weightsBySource.put(sourceId, Collections.unmodifiableMap(new LinkedHashMap<>(auraWeights)));
        });
        return Collections.unmodifiableMap(weightsBySource);
    }
}
