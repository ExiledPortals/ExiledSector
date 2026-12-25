package exiledsector.items.starchart;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.charts.layout.ChartLayoutGenerator;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemIdAliases;
import exiledsector.items.ItemType;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StarChartDefinitions {

    public static final String DATA_PATH = ExiledSector.configPath("star_charts.csv");
    static final String SYSTEM_TYPE_COLUMN = "system_type";
    static final String MIN_TIER_COLUMN = "min_tier";
    public static final String ANY_SYSTEM_TYPE = "any";
    public static final List<String> SYSTEM_TYPES = ChartLayoutGenerator.ALLOWED_TYPES.stream().map(Enum::name).toList();
    private static final Logger LOG = Logger.getLogger(StarChartDefinitions.class);
    private static final CsvTable<Placements> PLACEMENTS = new CsvTable<>(DATA_PATH, "id", LOG, Placements.NONE, (csv, rows) -> parsePlacements(rows));

    private record Placements(Map<String, String> systemTypesById, Map<String, Integer> minTiersById) {

        static final Placements NONE = new Placements(Map.of(), Map.of());
    }

    private StarChartDefinitions() {
    }

    public static void load() {
        PLACEMENTS.load();
    }

    static String systemTypeProblem(String ownerId, String systemTypeText) {
        return ownerId + " has system type \"" + systemTypeText + "\"; expected one of " + SYSTEM_TYPES + " or " + ANY_SYSTEM_TYPE;
    }

    static String minTierProblem(String ownerId, String minTierText) {
        return ownerId + " has minimum tier \"" + minTierText + "\"; expected a whole number from " + StarChart.LOWEST_TIER + " to "
                + StarChart.HIGHEST_DROP_TIER + " or blank";
    }

    public static void register(JSONArray rows) throws JSONException {
        PLACEMENTS.register(rows);
    }

    private static Placements parsePlacements(JSONArray rows) throws JSONException {
        List<ItemDefinition> definitions = new ArrayList<>();
        Map<String, String> systemTypes = new LinkedHashMap<>();
        Map<String, Integer> minTiers = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, DATA_PATH, LOG, (index, row) -> {
            ItemDefinition definition = ItemDefinition.parseStarChart(row);
            String systemType = normalisedSystemType(ModCsv.text(row, SYSTEM_TYPE_COLUMN));
            if (systemType == null) {
                throw new IllegalArgumentException(systemTypeProblem(definition.id(), ModCsv.text(row, SYSTEM_TYPE_COLUMN)));
            }
            Integer minTier = parsedMinTier(ModCsv.text(row, MIN_TIER_COLUMN));
            if (minTier == null) {
                throw new IllegalArgumentException(minTierProblem(definition.id(), ModCsv.text(row, MIN_TIER_COLUMN)));
            }
            ItemDefinition shipItem = ItemDefinitions.get(definition.id());
            if ((shipItem != null && shipItem.type() != ItemType.STAR_CHART) || systemTypes.containsKey(definition.id())) {
                throw new IllegalArgumentException(definition.id() + " is already defined");
            }
            definitions.add(definition);
            systemTypes.put(definition.id(), systemType);
            if (minTier > StarChart.LOWEST_TIER) {
                minTiers.put(definition.id(), minTier);
            }
        });
        ItemDefinitions.registerOwnType(ItemType.STAR_CHART, definitions);
        return new Placements(Collections.unmodifiableMap(systemTypes), Collections.unmodifiableMap(minTiers));
    }

    static String normalisedSystemType(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty() || trimmed.equalsIgnoreCase(ANY_SYSTEM_TYPE)) {
            return ANY_SYSTEM_TYPE;
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        return SYSTEM_TYPES.contains(upper) ? upper : null;
    }

    static Integer parsedMinTier(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            return StarChart.LOWEST_TIER;
        }
        try {
            int minTier = Integer.parseInt(trimmed);
            return minTier >= StarChart.LOWEST_TIER && minTier <= StarChart.HIGHEST_DROP_TIER ? minTier : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String systemType(String definitionId) {
        String systemType = definitionId == null ? null : PLACEMENTS.get().systemTypesById().get(ItemIdAliases.currentId(definitionId));
        return systemType == null ? ANY_SYSTEM_TYPE : systemType;
    }

    public static int minTier(String definitionId) {
        Integer minTier = definitionId == null ? null : PLACEMENTS.get().minTiersById().get(ItemIdAliases.currentId(definitionId));
        return minTier == null ? StarChart.LOWEST_TIER : minTier;
    }

    public static int tierAtLeastMinimum(String definitionId, int tier) {
        return Math.max(minTier(definitionId), StarChart.clampTier(tier));
    }

    public static boolean rollsAtTier(String definitionId, int tier) {
        return minTier(definitionId) <= StarChart.clampTier(tier);
    }
}
