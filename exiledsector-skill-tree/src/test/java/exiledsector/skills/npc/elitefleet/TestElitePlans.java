package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.TestCsv;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONException;

import static org.mockito.Mockito.when;

public final class TestElitePlans {

    public static final String PATROL_LARGE = "patrolLarge";
    public static final String PATROL_SMALL = "patrolSmall";
    public static final String VANILLA_PATROL_NAME = "Detachment";
    private static final String ROLE_ROWS = "["
            + "{\"role\": \"brawler\", \"focus\": \"close_range:2\"},"
            + "{\"role\": \"artillery\", \"focus\": \"long_range:2\"},"
            + "{\"role\": \"support\", \"focus\": \"anti_fighter:2\"}]";
    private static final String SIEGE_AND_RAIDER_ROWS = "["
            + "{\"plan\": \"siege\", \"tech\": \"10\", \"weapon_weights\": \"hellbore:2; lightmg:0\","
            + " \"roles\": \"artillery:3\", \"weapon_bias\": \"long_range:2\", \"tree_focus\": \"long_range:1.5\","
            + " \"officer_skills\": \"gunnery_implants:2\"},"
            + "{\"plan\": \"raiders\", \"tech\": \"30\", \"roles\": \"brawler:2\", \"weapon_bias\": \"short_range:1\"}]";
    private static final String MARKET_FACTION_ROWS = "["
            + "{\"faction\": \"hegemony\", \"market\": \"yes\", \"tech\": \"10\"},"
            + "{\"faction\": \"modded_navy\", \"market\": \"yes\", \"tech\": \"30\"},"
            + "{\"faction\": \"pirates\", \"market\": \"yes\", \"tech\": \"31\"},"
            + "{\"faction\": \"independent\", \"market\": \"yes\", \"tech\": \"50\"},"
            + "{\"faction\": \"lions_guard\", \"market\": \"yes\", \"tech\": \"50\"},"
            + "{\"faction\": \"modded_drones\", \"market\": \"no\", \"tech\": \"10\"}]";

    private TestElitePlans() {
    }

    public static void load(SettingsAPI settings, JSONArray planRows) throws JSONException {
        TestCsv.serve(settings, "role", NpcRoles.DATA_PATH, new JSONArray(ROLE_ROWS));
        TestCsv.serve(settings, NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH, planRows);
        NpcRoles.load();
        NpcElitePlans.load();
    }

    public static void load(JSONArray planRows) throws JSONException {
        try (TestGame game = TestGame.open()) {
            load(game.settings(), planRows);
        }
    }

    public static void loadSiegeAndRaiders(SettingsAPI settings) throws JSONException {
        load(settings, new JSONArray(SIEGE_AND_RAIDER_ROWS));
        TestCsv.serve(settings, NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, new JSONArray(MARKET_FACTION_ROWS));
        NpcFactionTech.load();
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
