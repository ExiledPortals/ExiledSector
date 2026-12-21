package exiledsector.skills.npc.plan;

import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.weapon.NpcJobs;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NpcBuildPlans {

    public static final String DATA_PATH = "data/config/exiledSector/npc_build_plans.csv";
    public static final String PLAN_COLUMN = "plan";
    public static final String DEFAULT_PLAN_SUFFIX = "_default";
    static final String SLOT_COLUMN = "slot";
    static final String HULLS_COLUMN = "hulls";
    static final String SHARE_COLUMN = "share";
    static final String MAIN_COLUMN = "main";
    static final String COMPLEMENT_COLUMN = "complement";
    static final String RANGE_COLUMN = "range";
    static final String ROLE_COLUMN = "role";
    static final String JOB_COLUMN = "job";
    static final String PRESSURE_COLUMN = "pressure";
    static final String SPIKE_COLUMN = "spike";
    static final String FINISHER_COLUMN = "finisher";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String SAFETY_OVERRIDES_COLUMN = "safety_overrides";
    static final String CONVERTED_HANGAR_COLUMN = "converted_hangar";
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

    private static String groupIds() {
        return Arrays.stream(NpcWeaponFamily.values()).map(NpcWeaponFamily::tag).collect(Collectors.joining(", "));
    }

    private static List<NpcBuildPlan> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Set<String> roleIds = NpcRoles.all().stream().map(NpcRole::id).collect(Collectors.toSet());
        Map<String, List<NpcPlanSlot>> slotsByPlan = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, PLAN_COLUMN, (planId, row) -> {
            NpcPlanSlot slot = parseSlot(csv, planId, row, roleIds);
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

    private static NpcPlanSlot parseSlot(CsvRows csv, String planId, JSONObject row, Set<String> roleIds) {
        String slotId = ModCsv.text(row, SLOT_COLUMN);
        if (slotId.isEmpty()) {
            csv.skipRow(planId, "a row has no slot id");
            return null;
        }
        String slotLabel = planId + "." + slotId;
        String mainText = ModCsv.text(row, MAIN_COLUMN);
        NpcWeaponFamily mainGroup = NpcWeaponFamily.byTag(mainText);
        if (mainGroup == null) {
            csv.skipRow(slotLabel, "its main group '" + mainText + "' is not one of " + groupIds());
            return null;
        }
        return new NpcPlanSlot(slotId, hulls(csv, slotLabel, ModCsv.text(row, HULLS_COLUMN)), share(csv, slotLabel, ModCsv.text(row, SHARE_COLUMN)),
                mainGroup, groups(csv, slotLabel, COMPLEMENT_COLUMN, ModCsv.text(row, COMPLEMENT_COLUMN)),
                range(csv, slotLabel, ModCsv.text(row, RANGE_COLUMN)), knownId(csv, slotLabel, ROLE_COLUMN, ModCsv.text(row, ROLE_COLUMN), roleIds),
                knownId(csv, slotLabel, JOB_COLUMN, ModCsv.text(row, JOB_COLUMN), Set.copyOf(NpcJobs.ids())),
                groups(csv, slotLabel, PRESSURE_COLUMN, ModCsv.text(row, PRESSURE_COLUMN)),
                groups(csv, slotLabel, SPIKE_COLUMN, ModCsv.text(row, SPIKE_COLUMN)),
                groups(csv, slotLabel, FINISHER_COLUMN, ModCsv.text(row, FINISHER_COLUMN)), treeFocus(csv, row, slotLabel),
                csv.weights(row, OFFICER_SKILLS_COLUMN, slotLabel, Set.copyOf(NpcOfficerSkills.MANAGED_SKILL_IDS)),
                csv.fraction(row, SAFETY_OVERRIDES_COLUMN, 0f, slotLabel), csv.fraction(row, CONVERTED_HANGAR_COLUMN, 0f, slotLabel));
    }

    private static NpcPlanHulls hulls(CsvRows csv, String slotLabel, String hullsText) {
        List<String> unknownTokens = new ArrayList<>();
        NpcPlanHulls hulls = NpcPlanHulls.parse(CsvRows.entries(hullsText), unknownTokens);
        unknownTokens.forEach(token -> csv.problem(slotLabel, HULLS_COLUMN, token + " (not a hull size or a hull fact)"));
        return hulls;
    }

    private static NpcPlanShare share(CsvRows csv, String slotLabel, String shareText) {
        NpcPlanShare share = NpcPlanShare.parse(shareText);
        if (share == null) {
            csv.problem(slotLabel, SHARE_COLUMN, shareText + " (needs min-max from 0 to 1, one number or " + NpcPlanShare.REST + ")");
            return ANY_SHARE;
        }
        return share;
    }

    private static NpcPlanRange range(CsvRows csv, String slotLabel, String rangeText) {
        NpcPlanRange range = NpcPlanRange.byId(rangeText);
        if (range == null) {
            csv.problem(slotLabel, RANGE_COLUMN, rangeText + " (needs close, mid or long)");
            return NpcPlanRange.MID;
        }
        return range;
    }

    private static String knownId(CsvRows csv, String slotLabel, String column, String idText, Set<String> knownIds) {
        if (knownIds.contains(idText)) {
            return idText;
        }
        csv.problem(slotLabel, column, idText + " (unknown id)");
        return null;
    }

    private static Set<NpcWeaponFamily> groups(CsvRows csv, String slotLabel, String column, String groupsText) {
        Set<NpcWeaponFamily> groups = EnumSet.noneOf(NpcWeaponFamily.class);
        for (String groupId : CsvRows.entries(groupsText)) {
            NpcWeaponFamily group = NpcWeaponFamily.byTag(groupId);
            if (group == null) {
                csv.problem(slotLabel, column, groupId + " (not one of " + groupIds() + ")");
            } else {
                groups.add(group);
            }
        }
        return groups;
    }

    private static Map<String, Float> treeFocus(CsvRows csv, JSONObject row, String slotLabel) {
        Map<String, Float> focus = new LinkedHashMap<>();
        csv.weights(row, TREE_FOCUS_COLUMN, slotLabel, null).forEach((tag, weight) -> {
            if (NpcFocus.isFocusTag(tag)) {
                focus.put(tag, weight);
            } else {
                csv.problem(slotLabel, TREE_FOCUS_COLUMN, tag + " (not a ship theme tag or NPC tag)");
            }
        });
        return focus;
    }
}
