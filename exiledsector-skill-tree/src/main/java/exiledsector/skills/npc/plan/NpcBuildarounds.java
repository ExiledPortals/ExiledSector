package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.faction.NpcTechLevel;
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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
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
    private static final String WING_ID_GROUP = "wing";
    private static final String EVERY_BAY_GROUP = "everyBay";
    private static final String NODE_ENTRY_HELP = " (needs a node type, optionally followed in brackets by the hull sizes that take it, if eligible when only"
            + " hulls able to take it need it, integrated when it must be integrated, if shield_hull, if armour_hull or if phase_hull when only hulls with"
            + " that main defence take it, if and a ship fact when only ships holding it take it, arc and a number of degrees when it is taken as often as"
            + " it takes to bring the shield arc up to that, chance and a share from 0 to 1 when only that share of ships take it, and optional when it is"
            + " taken only once every other node is held, such as rift_harmonics (integrated), escort_package (if eligible), shield_arc (arc 300), nav_relay"
            + " (chance 0.5) or restriction_breeds_creativity (optional), with node types joined by | when any one of them will do; a node takes one ship"
            + " fact and one main defence, and optional doesn't go with arc)";
    private static final Pattern WING_ENTRY = Pattern.compile("(?<" + WING_ID_GROUP + ">[^\\s()]+)\\s*(?<" + EVERY_BAY_GROUP + ">\\(\\s*" + EVERY_BAY
            + "\\s*\\))?");
    public static final Set<String> PERSONALITY_IDS = Set.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY, Personalities.AGGRESSIVE,
            Personalities.RECKLESS);
    private static final Map<String, NpcTechLevel> TECH_LEVELS_BY_TAG = EnumKeys.index(NpcTechLevel.values(), NpcTechLevel::tag);
    private static final Map<String, WingRole> WING_ROLES_BY_ID = EnumKeys.index(WingRole.values(), wingRole -> wingRole.name().toLowerCase(Locale.ROOT));
    private static final Logger LOG = Logger.getLogger(NpcBuildarounds.class);
    private static final CsvTable<Map<String, NpcBuildaround>> BUILDAROUNDS = new CsvTable<>(DATA_PATH, BUILDAROUND_COLUMN, LOG, Map.of(),
            (csv, rows) -> csv.rowsById(rows, BUILDAROUND_COLUMN, (buildaroundId, row) -> parseBuildaround(csv, buildaroundId, row)));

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

    private static NpcBuildaround parseBuildaround(CsvRows csv, String buildaroundId, JSONObject row) {
        List<NpcRequiredNode> nodes = nodes(csv, row, buildaroundId);
        if (nodes.isEmpty()) {
            csv.skipRow(buildaroundId, "it names no node type");
            return null;
        }
        return new NpcBuildaround(buildaroundId, nodes, wings(csv, row, buildaroundId),
                csv.oneOf(row, PERSONALITY_COLUMN, buildaroundId, CsvRows.knownIds(new TreeSet<>(PERSONALITY_IDS))), weaponRules(csv, row, buildaroundId),
                csv.weights(row, LEAN_COLUMN, buildaroundId, Set.copyOf(NpcElitePlan.WEAPON_BIAS_TAGS)),
                NpcShipBuilds.treeFocus(csv, row, buildaroundId, TREE_FOCUS_COLUMN),
                csv.manyOf(row, OFFICER_SKILLS_COLUMN, buildaroundId, CsvRows.knownIds(NpcOfficerSkills.MANAGED_SKILL_IDS)),
                csv.oneOf(row, AFFINITY_COLUMN, buildaroundId, TECH_LEVELS_BY_TAG),
                Set.copyOf(csv.manyOf(row, HULLS_COLUMN, buildaroundId, NpcPlanHulls.HULL_SIZES_BY_ID)),
                csv.oneOf(row, ROOT_COLUMN, buildaroundId, TECH_LEVELS_BY_TAG),
                csv.wholeNumber(row, D_MODS_COLUMN, NpcBuildaround.ANY_D_MODS, 0, NpcBuildaround.MAX_D_MODS, buildaroundId),
                Set.copyOf(CsvRows.entries(ModCsv.text(row, PREFERRED_HULL_MODS_COLUMN))),
                criticalStrikeChance(csv, row, buildaroundId), auraRule(csv, row, buildaroundId, nodes));
    }

    private static List<NpcRequiredNode> nodes(CsvRows csv, JSONObject row, String buildaroundId) {
        List<NpcRequiredNode> nodes = new ArrayList<>();
        Set<List<String>> listedTypeIds = new HashSet<>();
        for (String nodeText : CsvRows.entries(ModCsv.text(row, NODES_COLUMN))) {
            NpcRequiredNode node = NpcRequiredNode.parse(nodeText);
            if (node == null) {
                csv.problem(buildaroundId, NODES_COLUMN, nodeText + NODE_ENTRY_HELP);
            } else if (listedTypeIds.add(node.typeIds())) {
                nodes.add(node);
            } else {
                csv.problem(buildaroundId, NODES_COLUMN, nodeText + " (the row already lists this node; give it one entry with every condition)");
            }
        }
        return nodes;
    }

    private static NpcWeaponRules weaponRules(CsvRows csv, JSONObject row, String buildaroundId) {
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
        return new NpcWeaponRules(weaponRules);
    }

    private static NpcWingRule wings(CsvRows csv, JSONObject row, String buildaroundId) {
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
        WingRole wingRole = csv.oneOf(row, WING_ROLE_COLUMN, buildaroundId, WING_ROLES_BY_ID);
        if (wingRole != null && everyBayWingId != null) {
            csv.problem(buildaroundId, WING_ROLE_COLUMN, wingRole.name().toLowerCase(Locale.ROOT) + " (" + everyBayWingId + " already fills every bay)");
            wingRole = null;
        }
        return new NpcWingRule(wingIds, everyBayWingId, wingRole);
    }

    private static float criticalStrikeChance(CsvRows csv, JSONObject row, String buildaroundId) {
        float chance = csv.number(row, CRITICAL_STRIKE_CHANCE_COLUMN, 0f, buildaroundId);
        if (chance >= 0f && chance <= MAX_CRITICAL_STRIKE_CHANCE) {
            return chance;
        }
        csv.problem(buildaroundId, CRITICAL_STRIKE_CHANCE_COLUMN, chance + " (needs a percentage from 0 to 100)");
        return 0f;
    }

    private static NpcAuraRule auraRule(CsvRows csv, JSONObject row, String buildaroundId, List<NpcRequiredNode> nodes) {
        int auraCount = csv.wholeNumber(row, AURA_COUNT_COLUMN, 0, 0, NpcAuraRule.MAX_AURAS, buildaroundId);
        int auraShips = csv.wholeNumber(row, AURA_SHIPS_COLUMN, NpcAuraRule.DEFAULT_SHIPS, 1, Integer.MAX_VALUE, buildaroundId);
        if (auraCount > 0 && nodes.stream().anyMatch(node -> node.typeIds().contains(NpcSafetyOverrides.TYPE_ID))) {
            csv.problem(buildaroundId, AURA_COUNT_COLUMN, auraCount + " (a ship with Safety Overrides carries no auras)");
            return NpcAuraRule.NONE;
        }
        return auraCount == 0 ? NpcAuraRule.NONE : new NpcAuraRule(auraCount, auraShips, csv.weights(row, AURAS_COLUMN, buildaroundId, null));
    }

    public static List<String> wingRoleIds() {
        return WING_ROLES_BY_ID.keySet().stream().sorted().toList();
    }
}
