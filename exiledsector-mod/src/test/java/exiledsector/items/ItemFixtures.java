package exiledsector.items;

import exiledsector.ExiledSector;
import exiledsector.TestCsv;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import static exiledsector.items.HullItemRows.MILITARY;
import static exiledsector.items.HullItemRows.MILITARY_PREFIXES;
import static exiledsector.items.HullItemRows.MILITARY_SECTION;
import static exiledsector.items.HullItemRows.MILITARY_SUFFIXES;
import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.shippedRows;

public final class ItemFixtures {

    public static final String SUBROUTINE = "test_subroutine";
    public static final String ITEM_ID_ALIASES_PATH = ExiledSector.configPath(ItemIdAliases.DATA_FILE);

    private ItemFixtures() {
    }

    public static JSONObject subroutineRow(String id) throws JSONException {
        return subroutineRow(id, SubroutineKind.MODSPEC_CACHE);
    }

    public static JSONObject subroutineRow(String id, SubroutineKind subroutineKind) throws JSONException {
        return subroutineRow(id, subroutineKind.id());
    }

    public static JSONObject doctrineArchiveRow(String id) throws JSONException {
        return subroutineRow(id, SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND);
    }

    private static JSONObject subroutineRow(String id, String kindText) throws JSONException {
        return new JSONObject()
                .put("id", id)
                .put("name", "Test Subroutine")
                .put("icon", "graphics/icons/cargo/chip1.png")
                .put("rarity", "20")
                .put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, kindText);
    }

    public static void registerShippedItems() throws Exception {
        ItemModifiers.register(shippedRows(ItemModifiers.dataPath()));
        TestItemRows.register(shippedRows(SubroutineDefinitions.dataPath()), shippedRows(SectionItem.definitionsPath()));
    }

    public static void loadItemIdAliases(JSONArray rows) {
        TestCsv.load("alias", ITEM_ID_ALIASES_PATH, rows, ItemIdAliases::load);
    }

    public static void loadShippedItemIdAliases() throws Exception {
        loadItemIdAliases(shippedRows(ITEM_ID_ALIASES_PATH));
    }

    public static ItemDefinition registerMilitaryAndSubroutine() throws JSONException {
        TestItemRows.register(new JSONArray().put(row(MILITARY, MILITARY_SECTION, MILITARY_PREFIXES, MILITARY_SUFFIXES)).put(subroutineRow(SUBROUTINE)));
        return ItemDefinitions.get(SUBROUTINE);
    }
}
