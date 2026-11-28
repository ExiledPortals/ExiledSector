package exiledsector.items.drop;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class MarketHullItems {

    public static final String DATA_PATH = ExiledSector.configPath("market_hull_items.csv");
    static final String SUBMARKET_COLUMN = "submarket";
    static final String MIN_COUNT_COLUMN = "min_count";
    static final String MAX_COUNT_COLUMN = "max_count";
    static final int EFFECT_COUNT = 1;
    private static final Logger LOG = Logger.getLogger(MarketHullItems.class);
    private static final CsvTable<Map<String, CountRange>> RANGES_BY_SUBMARKET = new CsvTable<>(DATA_PATH, SUBMARKET_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    record CountRange(int min, int max) {
    }

    private MarketHullItems() {
    }

    public static void load() {
        RANGES_BY_SUBMARKET.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        RANGES_BY_SUBMARKET.register(rows);
    }

    private static Map<String, CountRange> parseTable(JSONArray rows) throws JSONException {
        Map<String, CountRange> ranges = new LinkedHashMap<>();
        CsvRows.forEachRow(rows, DATA_PATH, LOG, (index, row) -> {
            String submarketId = ModCsv.text(row, SUBMARKET_COLUMN);
            int min = wholeNumber(ModCsv.text(row, MIN_COUNT_COLUMN));
            int max = wholeNumber(ModCsv.text(row, MAX_COUNT_COLUMN));
            if (submarketId.isEmpty() || min < 0 || max < min) {
                throw new IllegalArgumentException("needs a submarket and counts with 0 <= min_count <= max_count");
            }
            ranges.put(submarketId, new CountRange(min, max));
        });
        return Collections.unmodifiableMap(ranges);
    }

    private static int wholeNumber(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static List<ItemData> roll(String submarketId, Random random) {
        CountRange range = submarketId == null ? null : RANGES_BY_SUBMARKET.get().get(submarketId);
        List<ItemData> stocked = new ArrayList<>();
        if (range == null) {
            return stocked;
        }
        int count = range.min() + random.nextInt(range.max() - range.min() + 1);
        for (int i = 0; i < count; i++) {
            ItemDefinition definition = DroppableDefinitions.pickHullItemBasic(random, candidate -> ItemRoller.canRollModifierCount(candidate, EFFECT_COUNT));
            if (definition != null) {
                stocked.add(ItemData.rolled(definition, random.nextLong(), ItemRoll.withModifierCount(EFFECT_COUNT)));
            }
        }
        return stocked;
    }

    public static boolean isStock(ItemData itemData) {
        ItemDefinition definition = itemData == null ? null : itemData.definition();
        return definition != null && definition.isHullItem() && !definition.unique();
    }

    public static void clear() {
        RANGES_BY_SUBMARKET.clear();
    }
}
