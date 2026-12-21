package exiledsector.tools;

import exiledsector.effects.NpcSampleFleets;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EditorSampleFleetsTest {

    private static final Set<String> GAZE_SLOTS = Set.of("beam_anchor", "hil_brawler", "graviton_escort", "line_holder");
    private static final Set<String> HEGEMONY_SLOTS = Set.of("ballistic_line", "ballistic_artillery", "armoured_anchor", "carrier_support", "escort");

    @Test
    void aThemedPlanForcesItsThemeADefaultPlanRollsNoneAndEveryShipShowsItsBuildAndTheSlotItWouldTake() throws Exception {
        assumeTrue(NpcSampleFleets.available());

        try (EditorSampleFleets sampleFleets = new EditorSampleFleets()) {
            JSONObject gaze = sampleFleets.fleet(new JSONObject("{\"plan\": \"diktat_gaze_battery\", \"faction\": \"sindrian_diktat\","
                    + " \"fleetType\": \"patrolLarge\", \"fleetPoints\": 150, \"quality\": \"FACTION\", \"seed\": 1}"));
            JSONObject hegemony = sampleFleets.fleet(new JSONObject("{\"plan\": \"hegemony_default\", \"faction\": \"hegemony\","
                    + " \"fleetType\": \"patrolMedium\", \"fleetPoints\": 80, \"quality\": \"LOW\", \"level\": 10, \"seed\": 2}"));
            JSONObject examples = sampleFleets.slotExamples(new JSONObject("{\"plan\": \"diktat_gaze_battery\", \"slot\": \"beam_anchor\","
                    + " \"faction\": \"sindrian_diktat\", \"fleetType\": \"patrolLarge\", \"quality\": \"FACTION\", \"seed\": 1}"));

            assertFalse(gaze.has("error"), gaze.optString("error"));
            assertEquals("diktat_gaze_battery", gaze.getString("themeId"));
            assertShipsTakeSlotsOf(gaze.getJSONObject("ours").getJSONArray("ships"), GAZE_SLOTS);
            assertEquals(hullIds(gaze.getJSONObject("ours").getJSONArray("ships")), hullIds(gaze.getJSONObject("twin").getJSONArray("ships")));
            assertTrue(gaze.getJSONObject("ours").has("realised"));
            assertFalse(hegemony.has("error"), hegemony.optString("error"));
            assertTrue(hegemony.isNull("themeId"));
            assertTrue(hegemony.getJSONObject("ours").isNull("realised"));
            assertShipsTakeSlotsOf(hegemony.getJSONObject("ours").getJSONArray("ships"), HEGEMONY_SLOTS);
            assertFalse(examples.has("error"), examples.optString("error"));
            JSONArray exampleShips = examples.getJSONArray("ships");
            assertTrue(exampleShips.length() > 0 && exampleShips.length() <= EditorSampleFleets.DEFAULT_EXAMPLE_COUNT);
            for (int index = 0; index < exampleShips.length(); index++) {
                JSONObject ship = exampleShips.getJSONObject(index);
                assertEquals("beam_anchor", ship.getString("slot"));
                assertEquals("anchor", ship.getString("job"));
                assertTrue(Set.of("CRUISER", "CAPITAL_SHIP").contains(ship.getString("hullSize")));
                assertTrue(ship.getJSONArray("officerSkills").length() > 0);
            }
        }
    }

    private static void assertShipsTakeSlotsOf(JSONArray ships, Set<String> slotIds) throws Exception {
        assertTrue(ships.length() > 0);
        for (int index = 0; index < ships.length(); index++) {
            JSONObject ship = ships.getJSONObject(index);
            assertTrue(slotIds.contains(ship.getString("slot")), ship.getString("slot"));
            assertFalse(ship.getString("hullName").isEmpty());
            assertTrue(ship.getDouble("dp") > 0d);
            JSONArray weapons = ship.getJSONArray("weapons");
            for (int weaponIndex = 0; weaponIndex < weapons.length(); weaponIndex++) {
                assertFalse(weapons.getJSONObject(weaponIndex).getString("name").isEmpty());
            }
        }
    }

    private static List<String> hullIds(JSONArray ships) throws Exception {
        List<String> hullIds = new ArrayList<>();
        for (int index = 0; index < ships.length(); index++) {
            hullIds.add(ships.getJSONObject(index).getString("hullId"));
        }
        return hullIds;
    }
}
