package exiledsector.skills.npc.plan;

import exiledsector.ExiledSector;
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

public final class NpcShipBuilds {

    public static final String DATA_PATH = ExiledSector.configPath("npc_ship_builds.csv");
    public static final String BUILD_COLUMN = "build";
    static final String HULLS_COLUMN = "hulls";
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
    private static final Logger LOG = Logger.getLogger(NpcShipBuilds.class);
    private static final CsvTable<Map<String, NpcShipBuild>> BUILDS = new CsvTable<>(DATA_PATH, BUILD_COLUMN, LOG, Map.of(), NpcShipBuilds::parseTable);

    private NpcShipBuilds() {
    }

    public static void load() {
        BUILDS.load();
    }

    public static List<String> register(JSONArray rows) throws JSONException {
        return BUILDS.register(rows);
    }

    public static NpcShipBuild byId(String buildId) {
        return buildId == null ? null : BUILDS.get().get(buildId);
    }

    public static List<NpcShipBuild> all() {
        return List.copyOf(BUILDS.get().values());
    }

    private static Map<String, NpcShipBuild> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Set<String> roleIds = NpcRoles.all().stream().map(NpcRole::id).collect(Collectors.toSet());
        Map<String, NpcShipBuild> buildsById = new LinkedHashMap<>();
        CsvRows.forEachIdRow(rows, BUILD_COLUMN, (buildId, row) -> {
            NpcShipBuild shipBuild = parseBuild(csv, buildId, row, roleIds);
            if (shipBuild == null) {
                return;
            }
            if (buildsById.containsKey(buildId)) {
                csv.skipRow(buildId, "another Ship Build has this id");
            } else {
                buildsById.put(buildId, shipBuild);
            }
        });
        return Map.copyOf(buildsById);
    }

    private static NpcShipBuild parseBuild(CsvRows csv, String buildId, JSONObject row, Set<String> roleIds) {
        String mainText = ModCsv.text(row, MAIN_COLUMN);
        NpcWeaponFamily mainGroup = NpcWeaponFamily.byTag(mainText);
        if (mainGroup == null) {
            csv.skipRow(buildId, "its main group '" + mainText + "' is not one of " + groupIds());
            return null;
        }
        return new NpcShipBuild(buildId, hulls(csv, buildId, ModCsv.text(row, HULLS_COLUMN)), mainGroup,
                groups(csv, buildId, COMPLEMENT_COLUMN, ModCsv.text(row, COMPLEMENT_COLUMN)), range(csv, buildId, ModCsv.text(row, RANGE_COLUMN)),
                knownId(csv, buildId, ROLE_COLUMN, ModCsv.text(row, ROLE_COLUMN), roleIds),
                knownId(csv, buildId, JOB_COLUMN, ModCsv.text(row, JOB_COLUMN), Set.copyOf(NpcJobs.ids())),
                groups(csv, buildId, PRESSURE_COLUMN, ModCsv.text(row, PRESSURE_COLUMN)), groups(csv, buildId, SPIKE_COLUMN, ModCsv.text(row, SPIKE_COLUMN)),
                groups(csv, buildId, FINISHER_COLUMN, ModCsv.text(row, FINISHER_COLUMN)), treeFocus(csv, row, buildId, TREE_FOCUS_COLUMN),
                officerSkills(csv, row, buildId, OFFICER_SKILLS_COLUMN));
    }

    static Map<String, Float> treeFocus(CsvRows csv, JSONObject row, String rowLabel, String column) {
        Map<String, Float> focus = new LinkedHashMap<>();
        csv.weights(row, column, rowLabel, null).forEach((tag, weight) -> {
            if (NpcFocus.isFocusTag(tag)) {
                focus.put(tag, weight);
            } else {
                csv.problem(rowLabel, column, tag + " (not a ship theme tag or NPC tag)");
            }
        });
        return focus;
    }

    static Map<String, Float> officerSkills(CsvRows csv, JSONObject row, String rowLabel, String column) {
        return csv.weights(row, column, rowLabel, Set.copyOf(NpcOfficerSkills.MANAGED_SKILL_IDS));
    }

    private static String groupIds() {
        return Arrays.stream(NpcWeaponFamily.values()).map(NpcWeaponFamily::tag).collect(Collectors.joining(", "));
    }

    private static NpcPlanHulls hulls(CsvRows csv, String buildId, String hullsText) {
        List<String> unknownTokens = new ArrayList<>();
        NpcPlanHulls hulls = NpcPlanHulls.parse(CsvRows.entries(hullsText), unknownTokens);
        unknownTokens.forEach(token -> csv.problem(buildId, HULLS_COLUMN, token + " (not a hull size or a hull fact)"));
        return hulls;
    }

    private static NpcPlanRange range(CsvRows csv, String buildId, String rangeText) {
        NpcPlanRange range = NpcPlanRange.byId(rangeText);
        if (range == null) {
            csv.problem(buildId, RANGE_COLUMN, rangeText + " (needs close, mid or long)");
            return NpcPlanRange.MID;
        }
        return range;
    }

    private static String knownId(CsvRows csv, String buildId, String column, String idText, Set<String> knownIds) {
        if (idText.isEmpty() || knownIds.contains(idText)) {
            return idText.isEmpty() ? null : idText;
        }
        csv.problem(buildId, column, idText + " (unknown id)");
        return null;
    }

    private static Set<NpcWeaponFamily> groups(CsvRows csv, String buildId, String column, String groupsText) {
        Set<NpcWeaponFamily> groups = EnumSet.noneOf(NpcWeaponFamily.class);
        for (String groupId : CsvRows.entries(groupsText)) {
            NpcWeaponFamily group = NpcWeaponFamily.byTag(groupId);
            if (group == null) {
                csv.problem(buildId, column, groupId + " (not one of " + groupIds() + ")");
            } else {
                groups.add(group);
            }
        }
        return groups;
    }
}
