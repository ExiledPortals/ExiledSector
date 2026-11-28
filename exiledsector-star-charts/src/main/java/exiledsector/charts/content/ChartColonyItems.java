package exiledsector.charts.content;

import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.WeightedPick;
import exiledsector.items.crafting.material.MaterialItems;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public final class ChartColonyItems {

    static final String PATH = "data/config/exiledSector/chart_colony_items.csv";
    static final String ID_COLUMN = "id";
    static final String CEILING_ID = "ceiling";
    static final float DEFAULT_CEILING = 0.25f;
    private static final Logger LOG = Logger.getLogger(ChartColonyItems.class);
    private static final CsvTable<Table> TABLE = new CsvTable<>(PATH, ID_COLUMN, LOG, Table.EMPTY,
            (csv, rows) -> parseTable(csv, rows, itemId -> MaterialItems.spec(itemId) != null));

    record Item(String itemId, float weight) {
    }

    record Table(List<Item> items, float ceiling) {

        static final Table EMPTY = new Table(List.of(), DEFAULT_CEILING);

        Table {
            items = List.copyOf(items);
        }
    }

    private ChartColonyItems() {
    }

    public static void load() {
        TABLE.load();
    }

    static List<String> register(JSONArray rows, Predicate<String> itemExists) throws JSONException {
        return TABLE.register(rows, (csv, tableRows) -> parseTable(csv, tableRows, itemExists));
    }

    private static Table parseTable(CsvRows csv, JSONArray rows, Predicate<String> itemExists) throws JSONException {
        List<Item> items = new ArrayList<>();
        float[] ceiling = {DEFAULT_CEILING};
        CsvRows.forEachIdRow(rows, ID_COLUMN, (id, row) -> {
            float value = csv.number(row, "value", 0f, id);
            if (CEILING_ID.equals(id)) {
                if (value > 0f && value < 1f) {
                    ceiling[0] = value;
                } else {
                    csv.skipRow(id, "the ceiling must be above 0 and below 1, so an item is never certain; using " + DEFAULT_CEILING);
                }
            } else if (!(value > 0f)) {
                csv.skipRow(id, "an item needs a weight above 0");
            } else if (!itemExists.test(id)) {
                csv.skipRow(id, "no special item with this id is loaded");
            } else {
                items.add(new Item(id, value));
            }
        });
        return new Table(items, ceiling[0]);
    }

    public static void clear() {
        TABLE.clear();
    }

    static float ceiling() {
        return TABLE.get().ceiling();
    }

    static List<Item> items() {
        return TABLE.get().items();
    }

    static float chance(float tierChance, float bonusMult) {
        float rawChance = tierChance * Math.max(0f, bonusMult);
        if (!(rawChance > 0f)) {
            return 0f;
        }
        float softCeiling = TABLE.get().ceiling();
        return softCeiling * (1f - (float) Math.exp(-rawChance / softCeiling));
    }

    static String pick(Random random) {
        Item picked = WeightedPick.pick(TABLE.get().items(), Item::weight, random);
        return picked == null ? null : picked.itemId();
    }
}
