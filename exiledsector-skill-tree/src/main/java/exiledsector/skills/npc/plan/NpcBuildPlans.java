package exiledsector.skills.npc.plan;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NpcBuildPlans {

    public static final String DATA_PATH = ExiledSector.configPath("npc_build_plans.csv");
    public static final String PLAN_COLUMN = "plan";
    static final String SLOT_COLUMN = "slot";
    static final String SHARE_COLUMN = "share";
    static final NpcPlanShare NO_SHARE = new NpcPlanShare(0f, false, false);
    private static final Logger LOG = Logger.getLogger(NpcBuildPlans.class);
    private static final CsvTable<List<NpcBuildPlan>> PLANS = new CsvTable<>(DATA_PATH, PLAN_COLUMN, LOG, List.of(), NpcBuildPlans::parseTable);

    private NpcBuildPlans() {
    }

    public static void load() {
        PLANS.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return PLANS.register(rows);
    }

    public static List<NpcBuildPlan> all() {
        return PLANS.get();
    }

    public static NpcBuildPlan byId(String planId) {
        for (NpcBuildPlan plan : PLANS.get()) {
            if (plan.id().equals(planId)) {
                return plan;
            }
        }
        return null;
    }

    private static List<NpcBuildPlan> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, List<NpcPlanSlot>> slotsByPlan = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, PLAN_COLUMN, (planId, row) -> {
            NpcPlanSlot slot = parsePlacement(csv, planId, row);
            if (slot == null) {
                return;
            }
            List<NpcPlanSlot> planSlots = slotsByPlan.computeIfAbsent(planId, id -> new ArrayList<>());
            String slotLabel = planId + "." + slot.id();
            if (planSlots.stream().anyMatch(other -> other.id().equals(slot.id()))) {
                csv.skipRow(slotLabel, "the plan already has this slot");
            } else if (slot.share().rest() && planSlots.stream().anyMatch(other -> other.share().rest())) {
                csv.skipRow(slotLabel, "the plan already has a slot with the rest share");
            } else {
                planSlots.add(slot);
            }
        });
        List<NpcBuildPlan> plans = new ArrayList<>();
        slotsByPlan.forEach((planId, planSlots) -> plans.add(new NpcBuildPlan(planId, planSlots)));
        return List.copyOf(plans);
    }

    private static NpcPlanSlot parsePlacement(CsvRows csv, String planId, JSONObject row) {
        String slotId = ModCsv.text(row, SLOT_COLUMN);
        if (slotId.isEmpty()) {
            csv.skipRow(planId, "a row has no slot id");
            return null;
        }
        String slotLabel = planId + "." + slotId;
        NpcSlot slot = NpcSlots.byId(slotId);
        if (slot == null) {
            csv.skipRow(slotLabel, "its slot is not in " + NpcSlots.DATA_PATH);
            return null;
        }
        return slot.withShare(share(csv, slotLabel, ModCsv.text(row, SHARE_COLUMN)));
    }

    private static NpcPlanShare share(CsvRows csv, String slotLabel, String shareText) {
        NpcPlanShare share = NpcPlanShare.parse(shareText);
        if (share == null) {
            csv.problem(slotLabel, SHARE_COLUMN, shareText + " (needs a number from 0 to 1, that number followed by " + NpcPlanShare.OPTIONAL + ", or "
                    + NpcPlanShare.REST + ")");
            return NO_SHARE;
        }
        return share;
    }
}
