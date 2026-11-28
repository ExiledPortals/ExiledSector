package exiledsector.charts.content;

import exiledsector.compat.ChartModGates;
import exiledsector.charts.table.BuiltInTable;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.ModCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ChartPois {

    public static final String PATH = "data/config/exiledSector/chart_poi.csv";
    static final String ID_COLUMN = "id";
    static final Set<String> DERELICT_TYPES = Set.of("CIVILIAN", "SMALL", "MEDIUM", "LARGE");
    public static final List<String> KIND_NAMES = Arrays.stream(ChartPoi.Kind.values()).map(kind -> kind.name().toLowerCase(Locale.ROOT)).toList();
    private static final Logger LOG = Logger.getLogger(ChartPois.class);
    private static final CsvTable<List<ChartPoi>> POIS = new CsvTable<>(PATH, ID_COLUMN, LOG, List.of(), ChartPois::parseTable);

    private ChartPois() {
    }

    public static void load() {
        ModCsv.load(ID_COLUMN, PATH, LOG, ChartPois::register);
    }

    public static void register(JSONArray rows) throws JSONException {
        POIS.register(rows);
        LOG.info("[ExiledSector] Star Chart systems can place " + POIS.get().size() + " kinds of point of interest");
    }

    private static List<ChartPoi> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, ChartPoi> loaded = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            ChartPoi poi = parse(csv, row, id);
            if (poi != null) {
                loaded.put(id, poi);
            }
        });
        return List.copyOf(loaded.values());
    }

    private static ChartPoi parse(CsvRows csv, JSONObject row, String id) {
        ChartPoi.Kind kind = ChartPoi.Kind.parse(ModCsv.text(row, "kind"));
        String entityType = ModCsv.text(row, "entity");
        if (kind == null) {
            csv.skipRow(id, "kind must be one of " + KIND_NAMES);
            return null;
        }
        if (entityType.isEmpty()) {
            csv.skipRow(id, "no entity type");
            return null;
        }
        String derelictType = ModCsv.text(row, "derelict_type").toUpperCase(Locale.ROOT);
        if (kind == ChartPoi.Kind.DERELICT && !DERELICT_TYPES.contains(derelictType)) {
            csv.skipRow(id, "a derelict needs derelict_type " + DERELICT_TYPES);
            return null;
        }
        BuiltInTable.TierRange tiers = BuiltInTable.TierRange.parse(csv, row, id);
        return new ChartPoi(id, kind, entityType, ModCsv.text(row, "salvage_spec"), derelictType, csv.number(row, "cost", 1f, id),
                csv.number(row, "weight", 1f, id), tiers.minTier(), tiers.maxTier(), csv.flag(row, "guarded", false, id),
                ModCsv.text(row, "requires_mod"), CsvRows.entries(ModCsv.text(row, "planet_categories")), CsvRows.entries(ModCsv.text(row, "biomes")));
    }

    public static List<ChartPoi> all() {
        return POIS.get();
    }

    public static ChartPoi byId(String id) {
        for (ChartPoi poi : POIS.get()) {
            if (poi.id().equals(id)) {
                return poi;
            }
        }
        return null;
    }

    static List<ChartPoi> lootAt(List<ChartPoi> candidates, int tier) {
        List<ChartPoi> eligible = new ArrayList<>();
        for (ChartPoi poi : candidates) {
            if (poi.allowedAt(tier) && poi.cost() > 0f && poi.weight() > 0f && requirementMet(poi)) {
                eligible.add(poi);
            }
        }
        return eligible;
    }

    public static List<ChartPoi> inBiome(List<ChartPoi> candidates, String biomeId) {
        boolean ownSites = hasOwnSites(candidates, biomeId);
        List<ChartPoi> members = new ArrayList<>();
        for (ChartPoi poi : candidates) {
            if (ownSites ? poi.biomes().contains(biomeId) : poi.biomes().isEmpty()) {
                members.add(poi);
            }
        }
        return members;
    }

    public static boolean hasOwnSites(List<ChartPoi> candidates, String biomeId) {
        if (biomeId == null) {
            return false;
        }
        for (ChartPoi poi : candidates) {
            if (poi.biomes().contains(biomeId)) {
                return true;
            }
        }
        return false;
    }

    static boolean requirementMet(ChartPoi poi) {
        return ChartModGates.met(poi.requiredMod());
    }

    static List<ChartPoi> ofKind(List<ChartPoi> candidates, ChartPoi.Kind kind) {
        List<ChartPoi> members = new ArrayList<>();
        for (ChartPoi poi : candidates) {
            if (poi.kind() == kind) {
                members.add(poi);
            }
        }
        return members;
    }

    public static void resetForTests() {
        POIS.clear();
    }
}
