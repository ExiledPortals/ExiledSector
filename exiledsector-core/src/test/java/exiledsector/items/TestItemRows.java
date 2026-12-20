package exiledsector.items;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class TestItemRows {

    private TestItemRows() {
    }

    public static void register(JSONArray rows) throws JSONException {
        JSONArray subroutineRows = new JSONArray();
        JSONArray sectionItemRows = new JSONArray();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            (row.has("section") ? sectionItemRows : subroutineRows).put(row);
        }
        register(subroutineRows, sectionItemRows);
    }

    public static void register(JSONArray subroutineRows, JSONArray sectionItemRows) throws JSONException {
        Map<String, JSONArray> rowsByPath = new LinkedHashMap<>();
        rowsByPath.put(ItemTypes.supportOf(HullItemType.SUBROUTINE).definitionsPath(), subroutineRows);
        rowsByPath.put(ItemTypes.supportOf(HullItemType.BRIDGE).definitionsPath(), sectionItemRows);
        ItemDefinitions.register(rowsByPath);
    }
}
