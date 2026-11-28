package exiledsector.items.crafting;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;

public final class ItemCraftingCosts {

    static final String DATA_FILE = "item_crafting.csv";
    private static final String ITEM_COLUMN = "item";
    private static final Logger LOG = Logger.getLogger(ItemCraftingCosts.class);
    private static final CsvTable<Map<String, Integer>> COSTS = new CsvTable<>(dataPath(), ITEM_COLUMN, LOG, Map.of(),
            (csv, rows) -> parseTable(rows));

    private ItemCraftingCosts() {
    }

    public static String dataPath() {
        return ExiledSector.configPath(DATA_FILE);
    }

    public static void load() {
        COSTS.load();
    }

    public static void register(JSONArray rows) throws JSONException {
        COSTS.register(rows);
    }

    private static Map<String, Integer> parseTable(JSONArray rows) throws JSONException {
        Map<String, Integer> loaded = new HashMap<>();
        CsvRows.forEachIdRow(rows, ITEM_COLUMN, (itemId, row) -> {
            String costText = ModCsv.text(row, "partsCost");
            if (costText.isEmpty()) {
                return;
            }
            try {
                loaded.put(itemId, Math.max(0, Integer.parseInt(costText)));
            } catch (NumberFormatException e) {
                LOG.error("Skipping the crafting cost for " + itemId + ": " + e.getMessage());
            }
        });
        return Map.copyOf(loaded);
    }

    public static int cost(String itemId, int fallback) {
        Integer configuredCost = COSTS.get().get(itemId);
        return configuredCost == null ? fallback : configuredCost;
    }

    public static void clear() {
        COSTS.clear();
    }
}
