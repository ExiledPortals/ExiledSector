package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.weapon.NpcWeaponProperty;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NpcBuildarounds {

    public static final String DATA_PATH = ExiledSector.configPath("npc_buildarounds.csv");
    public static final String BUILDAROUND_COLUMN = "buildaround";
    static final String NODES_COLUMN = "nodes";
    static final String WINGS_COLUMN = "wings";
    static final String EVERY_BAY = "every bay";
    static final String PERSONALITY_COLUMN = "personality";
    static final String WEAPONS_COLUMN = "weapons";
    static final String LEAN_COLUMN = "lean";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String AFFINITY_COLUMN = "affinity";
    static final String HULLS_COLUMN = "hulls";
    static final String ROOT_COLUMN = "root";
    static final String WING_ROLE_COLUMN = "wing_role";
    static final String D_MODS_COLUMN = "d_mods";
    static final String PREFERRED_HULL_MODS_COLUMN = "preferred_hull_mods";
    static final String CRITICAL_STRIKE_CHANCE_COLUMN = "critical_strike_chance";
    static final String AURA_COUNT_COLUMN = "aura_count";
    static final String AURA_SHIPS_COLUMN = "aura_ships";
    static final String AURAS_COLUMN = "auras";
    private static final float MAX_CRITICAL_STRIKE_CHANCE = 100f;
    private static final int NOT_A_WHOLE_NUMBER = -1;
    private static final String WING_ID_GROUP = "wing";
    private static final String EVERY_BAY_GROUP = "everyBay";
    private static final Pattern WING_ENTRY = Pattern.compile("(?<" + WING_ID_GROUP + ">[^\\s()]+)\\s*(?<" + EVERY_BAY_GROUP + ">\\(\\s*" + EVERY_BAY
            + "\\s*\\))?");
    public static final List<String> AFFINITY_TAGS = List.of("high_tech", "midline", "low_tech");
    static final Set<String> PERSONALITY_IDS = Set.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE,
            Personalities.RECKLESS);
    private static final Logger LOG = Logger.getLogger(NpcBuildarounds.class);
    private static final CsvTable<Map<String, NpcBuildaround>> BUILDAROUNDS = new CsvTable<>(DATA_PATH, BUILDAROUND_COLUMN, LOG, Map.of(),
            NpcBuildarounds::parseTable);

    private NpcBuildarounds() {
    }

    public static void load() {
        BUILDAROUNDS.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return BUILDAROUNDS.register(rows);
    }

    public static NpcBuildaround byId(String buildaroundId) {
        return buildaroundId == null ? null : BUILDAROUNDS.get().get(buildaroundId);
    }

    public static List<NpcBuildaround> all() {
        return List.copyOf(BUILDAROUNDS.get().values());
    }

    private static Map<String, NpcBuildaround> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Map<String, NpcBuildaround> buildaroundsById = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, BUILDAROUND_COLUMN, (buildaroundId, row) -> {
            NpcBuildaround buildaround = parseBuildaround(csv, buildaroundId, row);
            if (buildaround == null) {
                return;
            }
            if (buildaroundsById.containsKey(buildaroundId)) {
                csv.skipRow(buildaroundId, "another buildaround has this id");
            } else {
                buildaroundsById.put(buildaroundId, buildaround);
            }
        });
        return Map.copyOf(buildaroundsById);
    }

    private static NpcBuildaround parseBuildaround(CsvRows csv, String buildaroundId, JSONObject row) {
        List<NpcRequiredNode> nodes = new ArrayList<>();
        for (String nodeText : CsvRows.entries(ModCsv.text(row, NODES_COLUMN))) {
            NpcRequiredNode node = NpcRequiredNode.parse(nodeText);
            if (node == null) {
                csv.problem(buildaroundId, NODES_COLUMN, nodeText + " (needs a node type, optionally followed in brackets by the hull sizes"
                        + " that take it, if eligible when only hulls able to take it need it, integrated when it must be integrated, and arc and a"
                        + " number of degrees when it is taken as often as it takes to bring the shield arc up to that, and chance and a share from 0 to 1"
                        + " when only that share of ships take it, and optional when it is taken only once every other node is held, such as"
                        + " rift_harmonics (integrated), escort_package (if eligible), shield_arc (arc 300), nav_relay (chance 0.5) or"
                        + " restriction_breeds_creativity (optional), with node types joined by | when any one of them will do)");
            } else if (nodes.stream().noneMatch(listed -> listed.typeIds().equals(node.typeIds()))) {
                nodes.add(node);
            }
        }
        if (nodes.isEmpty()) {
            csv.skipRow(buildaroundId, "it names no node type");
            return null;
        }
        String personalityId = ModCsv.text(row, PERSONALITY_COLUMN).trim();
        if (!personalityId.isEmpty() && !PERSONALITY_IDS.contains(personalityId)) {
            csv.problem(buildaroundId, PERSONALITY_COLUMN, personalityId + " (needs one of " + String.join(", ", PERSONALITY_IDS.stream().sorted().toList())
                    + ")");
            personalityId = "";
        }
        List<NpcWeaponRule> weaponRules = new ArrayList<>();
        for (String ruleText : CsvRows.entries(ModCsv.text(row, WEAPONS_COLUMN))) {
            NpcWeaponRule rule = NpcWeaponRule.parse(ruleText);
            if (rule == null) {
                csv.problem(buildaroundId, WEAPONS_COLUMN, ruleText + " (needs property>=share or property<=share with a share from 0 to 1,"
                        + " property one of " + String.join(", ", NpcWeaponProperty.ids()) + " or " + NpcWeaponProperty.RANGE_OVER_PREFIX
                        + " followed by a base range, such as " + NpcWeaponProperty.RANGE_OVER_PREFIX + "700, joined with + when a weapon must match all of them"
                        + " and grouped as (a|b) when any one will do)");
            } else {
                weaponRules.add(rule);
            }
        }
        List<String> wingIds = new ArrayList<>();
        String everyBayWingId = null;
        for (String wingText : CsvRows.entries(ModCsv.text(row, WINGS_COLUMN))) {
            Matcher wingEntry = WING_ENTRY.matcher(wingText);
            boolean everyBay = wingEntry.matches() && wingEntry.group(EVERY_BAY_GROUP) != null;
            if (!wingEntry.matches() || everyBay && everyBayWingId != null) {
                csv.problem(buildaroundId, WINGS_COLUMN, wingText + " (needs a wing id, which one wing of the row may follow with (" + EVERY_BAY
                        + ") to fill every bay the others leave)");
                continue;
            }
            String wingId = wingEntry.group(WING_ID_GROUP);
            everyBayWingId = everyBay ? wingId : everyBayWingId;
            if (!wingIds.contains(wingId)) {
                wingIds.add(wingId);
            }
        }
        WingRole wingRole = wingRole(csv, row, buildaroundId);
        if (wingRole != null && everyBayWingId != null) {
            csv.problem(buildaroundId, WING_ROLE_COLUMN, wingRole.name().toLowerCase(Locale.ROOT) + " (" + everyBayWingId + " already fills every bay)");
            wingRole = null;
        }
        return new NpcBuildaround(buildaroundId, nodes, wingIds, personalityId.isEmpty() ? null : personalityId, new NpcWeaponRules(weaponRules),
                csv.weights(row, LEAN_COLUMN, buildaroundId, Set.copyOf(NpcElitePlan.WEAPON_BIAS_TAGS)),
                NpcShipBuilds.treeFocus(csv, row, buildaroundId, TREE_FOCUS_COLUMN), officerSkillIds(csv, row, buildaroundId),
                affinityTag(csv, row, buildaroundId), hullSizes(csv, row, buildaroundId), rootTag(csv, row, buildaroundId),
                wingRole, dModCount(csv, row, buildaroundId),
                Set.copyOf(CsvRows.entries(ModCsv.text(row, PREFERRED_HULL_MODS_COLUMN))), everyBayWingId,
                criticalStrikeChance(csv, row, buildaroundId), auraRule(csv, row, buildaroundId, nodes));
    }

    private static float criticalStrikeChance(CsvRows csv, JSONObject row, String buildaroundId) {
        String chanceText = ModCsv.text(row, CRITICAL_STRIKE_CHANCE_COLUMN).trim();
        if (chanceText.isEmpty()) {
            return 0f;
        }
        float chance = CsvRows.numberOrNaN(chanceText);
        if (chance >= 0f && chance <= MAX_CRITICAL_STRIKE_CHANCE) {
            return chance;
        }
        csv.problem(buildaroundId, CRITICAL_STRIKE_CHANCE_COLUMN, chanceText + " (needs a percentage from 0 to 100)");
        return 0f;
    }

    private static NpcAuraRule auraRule(CsvRows csv, JSONObject row, String buildaroundId, List<NpcRequiredNode> nodes) {
        String countText = ModCsv.text(row, AURA_COUNT_COLUMN).trim();
        String shipsText = ModCsv.text(row, AURA_SHIPS_COLUMN).trim();
        int auraCount = countText.isEmpty() ? 0 : wholeNumberOf(countText);
        int auraShips = shipsText.isEmpty() ? NpcAuraRule.DEFAULT_SHIPS : wholeNumberOf(shipsText);
        if (auraCount < 0 || auraCount > NpcAuraRule.MAX_AURAS) {
            csv.problem(buildaroundId, AURA_COUNT_COLUMN, countText + " (needs a whole number from 0 to " + NpcAuraRule.MAX_AURAS + ")");
            return NpcAuraRule.NONE;
        }
        if (auraShips < 1) {
            csv.problem(buildaroundId, AURA_SHIPS_COLUMN, shipsText + " (needs a whole number of 1 or more)");
            auraShips = NpcAuraRule.DEFAULT_SHIPS;
        }
        if (auraCount > 0 && nodes.stream().anyMatch(node -> node.typeIds().contains(NpcSafetyOverrides.TYPE_ID))) {
            csv.problem(buildaroundId, AURA_COUNT_COLUMN, countText + " (a ship with Safety Overrides carries no auras)");
            return NpcAuraRule.NONE;
        }
        return auraCount == 0 ? NpcAuraRule.NONE : new NpcAuraRule(auraCount, auraShips, csv.weights(row, AURAS_COLUMN, buildaroundId, null));
    }

    private static int dModCount(CsvRows csv, JSONObject row, String buildaroundId) {
        String dModText = ModCsv.text(row, D_MODS_COLUMN).trim();
        if (dModText.isEmpty()) {
            return NpcBuildaround.ANY_D_MODS;
        }
        int dModCount = wholeNumberOf(dModText);
        if (dModCount >= 0 && dModCount <= NpcBuildaround.MAX_D_MODS) {
            return dModCount;
        }
        csv.problem(buildaroundId, D_MODS_COLUMN, dModText + " (needs a whole number from 0 to " + NpcBuildaround.MAX_D_MODS + ")");
        return NpcBuildaround.ANY_D_MODS;
    }

    private static int wholeNumberOf(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return NOT_A_WHOLE_NUMBER;
        }
    }

    private static Set<HullSize> hullSizes(CsvRows csv, JSONObject row, String buildaroundId) {
        Set<HullSize> hullSizes = EnumSet.noneOf(HullSize.class);
        for (String hullSizeId : CsvRows.entries(ModCsv.text(row, HULLS_COLUMN))) {
            HullSize hullSize = NpcPlanHulls.HULL_SIZES_BY_ID.get(hullSizeId);
            if (hullSize == null) {
                csv.problem(buildaroundId, HULLS_COLUMN, hullSizeId + " (needs one of " + String.join(", ", NpcPlanHulls.HULL_SIZES_BY_ID.keySet()) + ")");
            } else {
                hullSizes.add(hullSize);
            }
        }
        return hullSizes;
    }

    private static WingRole wingRole(CsvRows csv, JSONObject row, String buildaroundId) {
        String wingRoleId = ModCsv.text(row, WING_ROLE_COLUMN).trim();
        if (wingRoleId.isEmpty()) {
            return null;
        }
        for (WingRole wingRole : WingRole.values()) {
            if (wingRole.name().toLowerCase(Locale.ROOT).equals(wingRoleId)) {
                return wingRole;
            }
        }
        csv.problem(buildaroundId, WING_ROLE_COLUMN, wingRoleId + " (needs one of " + String.join(", ", wingRoleIds()) + ")");
        return null;
    }

    public static List<String> wingRoleIds() {
        return List.of(WingRole.values()).stream().map(wingRole -> wingRole.name().toLowerCase(Locale.ROOT)).sorted().toList();
    }

    private static String rootTag(CsvRows csv, JSONObject row, String buildaroundId) {
        String rootTag = ModCsv.text(row, ROOT_COLUMN).trim();
        if (rootTag.isEmpty()) {
            return null;
        }
        if (!NpcTreeRoots.ROOT_TAGS.contains(rootTag)) {
            csv.problem(buildaroundId, ROOT_COLUMN, rootTag + " (needs one of " + String.join(", ", AFFINITY_TAGS) + ")");
            return null;
        }
        return rootTag;
    }

    private static List<String> officerSkillIds(CsvRows csv, JSONObject row, String buildaroundId) {
        List<String> skillIds = new ArrayList<>();
        for (String skillId : CsvRows.entries(ModCsv.text(row, OFFICER_SKILLS_COLUMN))) {
            if (!NpcOfficerSkills.MANAGED_SKILL_IDS.contains(skillId)) {
                csv.problem(buildaroundId, OFFICER_SKILLS_COLUMN, skillId + " (needs one of " + String.join(", ", NpcOfficerSkills.MANAGED_SKILL_IDS) + ")");
            } else if (!skillIds.contains(skillId)) {
                skillIds.add(skillId);
            }
        }
        return skillIds;
    }

    private static String affinityTag(CsvRows csv, JSONObject row, String buildaroundId) {
        String affinityTag = ModCsv.text(row, AFFINITY_COLUMN).trim();
        if (affinityTag.isEmpty()) {
            return null;
        }
        if (!AFFINITY_TAGS.contains(affinityTag)) {
            csv.problem(buildaroundId, AFFINITY_COLUMN, affinityTag + " (needs one of " + String.join(", ", AFFINITY_TAGS) + ")");
            return null;
        }
        return affinityTag;
    }
}
