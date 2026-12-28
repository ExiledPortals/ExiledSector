package exiledsector.skills.npc.elitefleet;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.tags.SkillTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class NpcElitePlans {

    public static final String DATA_PATH = ExiledSector.configPath("npc_elite_plans.csv");
    public static final String PLAN_COLUMN = "plan";
    static final String FACTIONS_COLUMN = "factions";
    static final String VOLUMES_COLUMN = "volumes";
    static final String TECH_COLUMN = "tech";
    static final String WEAPON_WEIGHTS_COLUMN = "weapon_weights";
    static final String ROLES_COLUMN = "roles";
    static final String WEAPON_BIAS_COLUMN = "weapon_bias";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String SPLASH_CHANCE_COLUMN = "splash_chance";
    private static final Logger LOG = Logger.getLogger(NpcElitePlans.class);
    private static final CsvTable<List<NpcElitePlan>> PLANS = new CsvTable<>(DATA_PATH, PLAN_COLUMN, LOG, List.of(), NpcElitePlans::parseTable);

    private NpcElitePlans() {
    }

    public static void load() {
        PLANS.load();
    }

    public static List<NpcElitePlan> all() {
        return PLANS.get();
    }

    public static NpcElitePlan byId(String planId) {
        for (NpcElitePlan plan : PLANS.get()) {
            if (plan.id().equals(planId)) {
                return plan;
            }
        }
        return null;
    }

    private static List<NpcElitePlan> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Set<String> roleIds = NpcRoles.all().stream().map(NpcRole::id).collect(Collectors.toSet());
        Set<String> volumes = Set.copyOf(SkillTags.FACTION_VOLUMES);
        Set<String> weaponBiasTags = Set.copyOf(NpcElitePlan.WEAPON_BIAS_TAGS);
        List<NpcElitePlan> plans = new ArrayList<>();
        CsvRows.forEachIdRow(rows, PLAN_COLUMN, (planId, row) -> {
            Map<String, Float> factionWeights = csv.weights(row, FACTIONS_COLUMN, planId, null);
            Map<String, Float> volumeWeights = csv.weights(row, VOLUMES_COLUMN, planId, volumes);
            if (factionWeights.isEmpty() && volumeWeights.isEmpty()) {
                csv.skipRow(planId, "it names no faction or volume, so no fleet could roll it");
                return;
            }
            plans.add(new NpcElitePlan(planId, factionWeights, volumeWeights, techPosition(csv, row, planId), weaponWeights(csv, row, planId),
                    csv.weights(row, ROLES_COLUMN, planId, roleIds),
                    csv.weights(row, WEAPON_BIAS_COLUMN, planId, weaponBiasTags), treeFocus(csv, row, planId),
                    csv.weights(row, OFFICER_SKILLS_COLUMN, planId, null), splashChance(csv, row, planId)));
        });
        return List.copyOf(plans);
    }

    private static Float techPosition(CsvRows csv, JSONObject row, String planId) {
        String positionText = ModCsv.text(row, TECH_COLUMN);
        if (positionText.isEmpty()) {
            return null;
        }
        Float position = NpcFactionTech.parsePosition(positionText);
        if (position == null) {
            csv.problem(planId, TECH_COLUMN, positionText + " (not a number from 0 to 100)");
        }
        return position;
    }

    private static Map<String, Float> weaponWeights(CsvRows csv, JSONObject row, String planId) {
        Map<String, Float> weights = new LinkedHashMap<>();
        csv.weights(row, WEAPON_WEIGHTS_COLUMN, planId, null).forEach((weaponId, weight) -> {
            if (weight == Math.round(weight)) {
                weights.put(weaponId, weight);
            } else {
                csv.problem(planId, WEAPON_WEIGHTS_COLUMN, weaponId + ":" + weight + " (not a whole number)");
            }
        });
        return weights;
    }

    private static Float splashChance(CsvRows csv, JSONObject row, String planId) {
        if (ModCsv.text(row, SPLASH_CHANCE_COLUMN).isEmpty()) {
            return null;
        }
        float chance = csv.fraction(row, SPLASH_CHANCE_COLUMN, Float.NaN, planId);
        return chance >= 0f && chance <= 1f ? chance : null;
    }

    private static Map<String, Float> treeFocus(CsvRows csv, JSONObject row, String planId) {
        Map<String, Float> focus = new LinkedHashMap<>();
        csv.weights(row, TREE_FOCUS_COLUMN, planId, null).forEach((tag, weight) -> {
            if (NpcFocus.isFocusTag(tag)) {
                focus.put(tag, weight);
            } else {
                csv.problem(planId, TREE_FOCUS_COLUMN, tag + " (not a ship theme tag or NPC tag)");
            }
        });
        return focus;
    }
}
