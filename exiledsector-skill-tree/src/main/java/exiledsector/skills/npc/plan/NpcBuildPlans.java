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
    static final String BUILDS_COLUMN = "builds";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String BUILDAROUND_COLUMN = "buildaround";
    static final String MIN_SPEED_COLUMN = "min_speed";
    static final NpcPlanShare ANY_SHARE = new NpcPlanShare(0f, 1f, false);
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
            NpcPlanSlot slot = parseSlot(csv, planId, row);
            if (slot == null) {
                return;
            }
            List<NpcPlanSlot> planSlots = slotsByPlan.computeIfAbsent(planId, id -> new ArrayList<>());
            String slotLabel = planId + "." + slot.id();
            if (planSlots.stream().anyMatch(other -> other.id().equals(slot.id()))) {
                csv.skipRow(slotLabel, "the plan already has a slot with this id");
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

    private static NpcPlanSlot parseSlot(CsvRows csv, String planId, JSONObject row) {
        String slotId = ModCsv.text(row, SLOT_COLUMN);
        if (slotId.isEmpty()) {
            csv.skipRow(planId, "a row has no slot id");
            return null;
        }
        String slotLabel = planId + "." + slotId;
        List<NpcShipBuild> shipBuilds = shipBuilds(csv, slotLabel, ModCsv.text(row, BUILDS_COLUMN));
        if (shipBuilds.isEmpty()) {
            csv.skipRow(slotLabel, "it names no known Ship Build from " + NpcShipBuilds.DATA_PATH);
            return null;
        }
        List<NpcWeightedBuildaround> buildarounds = new ArrayList<>();
        for (Map.Entry<String, Float> weightedId : csv.weights(row, BUILDAROUND_COLUMN, slotLabel, null).entrySet()) {
            NpcBuildaround buildaround = NpcBuildarounds.byId(weightedId.getKey());
            if (buildaround == null) {
                csv.skipRow(slotLabel, "its buildaround '" + weightedId.getKey() + "' is not in " + NpcBuildarounds.DATA_PATH);
                return null;
            }
            buildarounds.add(new NpcWeightedBuildaround(buildaround, weightedId.getValue()));
        }
        return new NpcPlanSlot(slotId, share(csv, slotLabel, ModCsv.text(row, SHARE_COLUMN)), shipBuilds,
                NpcShipBuilds.treeFocus(csv, row, slotLabel, TREE_FOCUS_COLUMN), NpcShipBuilds.officerSkills(csv, row, slotLabel, OFFICER_SKILLS_COLUMN),
                buildarounds, minSpeed(csv, slotLabel, ModCsv.text(row, MIN_SPEED_COLUMN)));
    }

    private static List<NpcShipBuild> shipBuilds(CsvRows csv, String slotLabel, String buildsText) {
        List<NpcShipBuild> shipBuilds = new ArrayList<>();
        for (String buildId : CsvRows.entries(buildsText)) {
            NpcShipBuild shipBuild = NpcShipBuilds.byId(buildId);
            if (shipBuild == null) {
                csv.problem(slotLabel, BUILDS_COLUMN, buildId + " (not a Ship Build in " + NpcShipBuilds.DATA_PATH + ")");
            } else if (!shipBuilds.contains(shipBuild)) {
                shipBuilds.add(shipBuild);
            }
        }
        return shipBuilds;
    }

    private static float minSpeed(CsvRows csv, String slotLabel, String minSpeedText) {
        if (minSpeedText.isBlank()) {
            return 0f;
        }
        float minSpeed = CsvRows.numberOrNaN(minSpeedText.trim());
        if (Float.isNaN(minSpeed) || minSpeed < 0f) {
            csv.problem(slotLabel, MIN_SPEED_COLUMN, minSpeedText + " (needs a top speed of 0 or more)");
            return 0f;
        }
        return minSpeed;
    }

    private static NpcPlanShare share(CsvRows csv, String slotLabel, String shareText) {
        NpcPlanShare share = NpcPlanShare.parse(shareText);
        if (share == null) {
            csv.problem(slotLabel, SHARE_COLUMN, shareText + " (needs min-max from 0 to 1, one number or " + NpcPlanShare.REST + ")");
            return ANY_SHARE;
        }
        return share;
    }
}
