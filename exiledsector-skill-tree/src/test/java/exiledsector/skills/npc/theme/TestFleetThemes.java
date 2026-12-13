package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.TestCsv;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;

import static org.mockito.Mockito.when;

public final class TestFleetThemes {

    public static final String PATROL_LARGE = "patrolLarge";
    public static final String PATROL_SMALL = "patrolSmall";
    public static final String VANILLA_PATROL_NAME = "Detachment";
    private static final String ROLE_ROWS = "["
            + "{\"role\": \"brawler\", \"focus\": \"close_range:2\"},"
            + "{\"role\": \"artillery\", \"focus\": \"long_range:2\"},"
            + "{\"role\": \"support\", \"focus\": \"anti_fighter:2\"}]";
    private static final String SIEGE_AND_RAIDER_ROWS = "["
            + "{\"theme\": \"siege\", \"factions\": \"hegemony:3\", \"volumes\": \"hegemony:1\", \"fleet_types\": \"patrolLarge:2; patrolMedium:1\","
            + " \"roles\": \"artillery:3\", \"weapon_bias\": \"long_range:2\", \"tree_focus\": \"long_range:1.5\","
            + " \"officer_skills\": \"gunnery_implants:2\", \"safety_overrides\": \"false\"},"
            + "{\"theme\": \"raiders\", \"factions\": \"pirates:1\", \"fleet_types\": \"patrolSmall:1; patrolLarge:1\","
            + " \"roles\": \"brawler:2\", \"weapon_bias\": \"short_range:1\", \"safety_overrides\": \"true\"}]";

    private TestFleetThemes() {
    }

    public static void load(SettingsAPI settings, JSONArray themeRows) throws JSONException {
        TestCsv.serve(settings, "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
        TestCsv.serve(settings, NpcFleetThemes.THEME_COLUMN, NpcFleetThemes.DATA_PATH, themeRows);
        NpcRoles.load();
        NpcFleetThemes.load();
    }

    public static void load(JSONArray themeRows) throws JSONException {
        try (TestGame game = TestGame.open()) {
            load(game.settings(), themeRows);
        }
    }

    public static void loadSiegeAndRaiders(SettingsAPI settings) throws JSONException {
        load(settings, new JSONArray(SIEGE_AND_RAIDER_ROWS));
    }

    public static void loadSiegeAndRaiders() throws JSONException {
        load(new JSONArray(SIEGE_AND_RAIDER_ROWS));
    }

    public static CampaignFleetAPI spawnedFleet(TestGame game, String factionId, String fleetType, String fleetId) {
        game.sector();
        CampaignFleetAPI fleet = TestFleet.fleet().faction(factionId).name(VANILLA_PATROL_NAME).build();
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.isAlive()).thenReturn(true);
        when(fleet.getFaction().getFleetTypeName(fleetType)).thenReturn(VANILLA_PATROL_NAME);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_FLEET_TYPE, fleetType);
        return fleet;
    }
}
