package exiledsector.skills.npc.plan;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcPlanRows {

    private static final Set<String> PLACEMENT_COLUMNS = Set.of(NpcBuildPlans.PLAN_COLUMN, NpcBuildPlans.SHARE_COLUMN);

    private NpcPlanRows() {
    }

    public static List<String> register(String planRowsWithSlotColumns) throws JSONException {
        JSONArray rows = new JSONArray(planRowsWithSlotColumns);
        Map<String, JSONObject> slotRowsById = new LinkedHashMap<>();
        JSONArray placementRows = new JSONArray();
        for (int rowIndex = 0; rowIndex < rows.length(); rowIndex++) {
            JSONObject row = rows.getJSONObject(rowIndex);
            JSONObject slotRow = new JSONObject();
            JSONObject placementRow = new JSONObject();
            for (String column : JSONObject.getNames(row)) {
                if (PLACEMENT_COLUMNS.contains(column)) {
                    placementRow.put(column, row.get(column));
                } else {
                    slotRow.put(column, row.get(column));
                }
            }
            placementRow.put(NpcBuildPlans.SLOT_COLUMN, row.optString(NpcBuildPlans.SLOT_COLUMN));
            slotRowsById.putIfAbsent(slotRow.optString(NpcSlots.SLOT_COLUMN), slotRow);
            placementRows.put(placementRow);
        }
        List<String> problems = new ArrayList<>(NpcSlots.register(new JSONArray(slotRowsById.values())));
        problems.addAll(NpcBuildPlans.register(placementRows));
        return problems;
    }
}
