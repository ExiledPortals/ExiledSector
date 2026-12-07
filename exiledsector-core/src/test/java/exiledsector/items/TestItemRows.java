package exiledsector.items;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.EnumMap;
import java.util.Map;

public final class TestItemRows {

    private TestItemRows() {
    }

    public static void register(JSONArray rows) throws JSONException {
        Map<ItemType, JSONArray> rowsByType = new EnumMap<>(ItemType.class);
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            ItemType type = row.has("section") ? ItemType.HULL_ITEM : ItemType.SUBROUTINE;
            rowsByType.computeIfAbsent(type, unused -> new JSONArray()).put(row);
        }
        ItemDefinitions.register(rowsByType);
    }

    public static void register(JSONArray subroutineRows, JSONArray hullItemRows) throws JSONException {
        Map<ItemType, JSONArray> rowsByType = new EnumMap<>(ItemType.class);
        rowsByType.put(ItemType.SUBROUTINE, subroutineRows);
        rowsByType.put(ItemType.HULL_ITEM, hullItemRows);
        ItemDefinitions.register(rowsByType);
    }
}
