package exiledsector.skills.npc.theme;

import exiledsector.ExiledSector;
import exiledsector.data.CsvRows;
import exiledsector.data.CsvTable;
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

public final class NpcFleetThemes {

    public static final String DATA_PATH = ExiledSector.configPath("npc_fleet_themes.csv");
    public static final String THEME_COLUMN = "theme";
    static final String FACTIONS_COLUMN = "factions";
    static final String VOLUMES_COLUMN = "volumes";
    static final String FLEET_TYPES_COLUMN = "fleet_types";
    static final String ROLES_COLUMN = "roles";
    static final String WEAPON_BIAS_COLUMN = "weapon_bias";
    static final String TREE_FOCUS_COLUMN = "tree_focus";
    static final String OFFICER_SKILLS_COLUMN = "officer_skills";
    static final String SAFETY_OVERRIDES_COLUMN = "safety_overrides";
    private static final Logger LOG = Logger.getLogger(NpcFleetThemes.class);
    private static final CsvTable<List<NpcFleetTheme>> THEMES = new CsvTable<>(DATA_PATH, THEME_COLUMN, LOG, List.of(), NpcFleetThemes::parseTable);

    private NpcFleetThemes() {
    }

    public static void load() {
        THEMES.load();
    }

    public static List<NpcFleetTheme> all() {
        return THEMES.get();
    }

    public static NpcFleetTheme byId(String themeId) {
        for (NpcFleetTheme theme : THEMES.get()) {
            if (theme.id().equals(themeId)) {
                return theme;
            }
        }
        return null;
    }

    private static List<NpcFleetTheme> parseTable(CsvRows csv, JSONArray rows) throws JSONException {
        Set<String> roleIds = NpcRoles.all().stream().map(NpcRole::id).collect(Collectors.toSet());
        Set<String> volumes = Set.copyOf(SkillTags.FACTION_VOLUMES);
        Set<String> weaponBiasTags = Set.copyOf(NpcFleetTheme.WEAPON_BIAS_TAGS);
        List<NpcFleetTheme> themes = new ArrayList<>();
        CsvRows.forEachIdRow(rows, THEME_COLUMN, (themeId, row) -> {
            Map<String, Float> fleetTypeWeights = csv.weights(row, FLEET_TYPES_COLUMN, themeId, null);
            if (fleetTypeWeights.isEmpty()) {
                csv.skipRow(themeId, "it names no fleet types, so no fleet could roll it");
                return;
            }
            themes.add(new NpcFleetTheme(themeId, csv.weights(row, FACTIONS_COLUMN, themeId, null), csv.weights(row, VOLUMES_COLUMN, themeId, volumes),
                    fleetTypeWeights, csv.weights(row, ROLES_COLUMN, themeId, roleIds), csv.weights(row, WEAPON_BIAS_COLUMN, themeId, weaponBiasTags),
                    treeFocus(csv, row, themeId), csv.weights(row, OFFICER_SKILLS_COLUMN, themeId, null),
                    csv.flag(row, SAFETY_OVERRIDES_COLUMN, false, themeId)));
        });
        return List.copyOf(themes);
    }

    private static Map<String, Float> treeFocus(CsvRows csv, JSONObject row, String themeId) {
        Map<String, Float> focus = new LinkedHashMap<>();
        csv.weights(row, TREE_FOCUS_COLUMN, themeId, null).forEach((tag, weight) -> {
            if (NpcFocus.isFocusTag(tag)) {
                focus.put(tag, weight);
            } else {
                csv.problem(themeId, TREE_FOCUS_COLUMN, tag + " (not a ship theme tag or NPC tag)");
            }
        });
        return focus;
    }
}
