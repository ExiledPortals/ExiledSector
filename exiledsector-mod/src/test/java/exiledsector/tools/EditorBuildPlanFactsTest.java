package exiledsector.tools;

import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EditorBuildPlanFactsTest {

    private static final String HEGEMONY_PLAN_REQUEST = "{\"buildPlanFacts\": {\"plans\": [{\"id\": \"hegemony_siege_line\", \"factions\": [\"hegemony\"],"
            + " \"weapons\": [\"heavymauler\", \"tachyonlance\"], \"builds\": [{\"id\": \"capital_gun\", \"hulls\": \"capital\", \"main\": \"ballistic\", \"complement\": \"missile\"},"
            + " {\"id\": \"carrier\", \"hulls\": \"bays\", \"main\": \"strikecraft\", \"complement\": \"\"},"
            + " {\"id\": \"phase_capital\", \"hulls\": \"capital; phase\", \"main\": \"beam\", \"complement\": \"\"},"
            + " {\"id\": \"typo\", \"hulls\": \"capital\", \"main\": \"railguns\", \"complement\": \"misile\"}]}]}}";

    @Test
    void aShipBuildListsTheFactionHullsItAdmitsAndTheKnownWeaponsAndWingsOfItsGroups() throws Exception {
        assumeTrue(VanillaWeaponData.available());

        JSONObject facts = new JSONObject(new EditorDescriber().respond(HEGEMONY_PLAN_REQUEST));
        JSONObject builds = facts.getJSONObject("plans").getJSONObject("hegemony_siege_line").getJSONObject("builds");
        JSONObject capitalGun = builds.getJSONObject("capital_gun");
        JSONObject carrier = builds.getJSONObject("carrier");

        assertTrue(strings(capitalGun.getJSONArray("hulls")).contains("onslaught"));
        assertFalse(strings(capitalGun.getJSONArray("hulls")).contains("dominator"));
        assertTrue(strings(capitalGun.getJSONObject("groups").getJSONArray("ballistic")).contains("heavymauler"));
        assertTrue(strings(capitalGun.getJSONObject("groups").getJSONArray("missile")).contains("harpoon"));
        assertFalse(strings(capitalGun.getJSONObject("groups").getJSONArray("ballistic")).contains("harpoon"));
        assertTrue(strings(carrier.getJSONArray("hulls")).containsAll(List.of("condor", "legion")));
        assertFalse(strings(carrier.getJSONArray("hulls")).contains("onslaught"));
        assertTrue(strings(carrier.getJSONObject("groups").getJSONArray("strikecraft")).contains("talon_wing"));
        assertEquals(List.of(), strings(builds.getJSONObject("phase_capital").getJSONArray("hulls")));
        assertEquals(List.of(), strings(builds.getJSONObject("typo").getJSONArray("hulls")));
        assertEquals(0, builds.getJSONObject("typo").getJSONObject("groups").length());
    }

    @Test
    void aPlanNamesTheWeightedWeaponsItsFactionsDoNotKnowAndListsTheirFacts() throws Exception {
        assumeTrue(VanillaWeaponData.available());

        JSONObject facts = new JSONObject(new EditorDescriber().respond(HEGEMONY_PLAN_REQUEST));

        assertEquals(List.of("tachyonlance"), strings(facts.getJSONObject("plans").getJSONObject("hegemony_siege_line").getJSONArray("unknownWeapons")));
        assertFalse(facts.getJSONObject("weapons").getJSONObject("tachyonlance").getString("name").isEmpty());
    }

    @Test
    void theAnswerDescribesEveryListedHullWeaponAndWing() throws Exception {
        assumeTrue(VanillaWeaponData.available());

        JSONObject facts = new JSONObject(new EditorDescriber().respond(HEGEMONY_PLAN_REQUEST));
        JSONObject onslaught = facts.getJSONObject("hulls").getJSONObject("onslaught");
        JSONObject legion = facts.getJSONObject("hulls").getJSONObject("legion");
        JSONObject heavyMauler = facts.getJSONObject("weapons").getJSONObject("heavymauler");

        assertTrue(strings(facts.getJSONArray("factions")).containsAll(List.of("hegemony", "tritachyon", "lions_guard")));
        assertFalse(facts.getJSONObject("hulls").has("ox"));
        assertFalse(facts.getJSONObject("hulls").has("atlas"));
        assertEquals("Onslaught", onslaught.getString("name"));
        assertEquals("CAPITAL_SHIP", onslaught.getString("size"));
        assertEquals("FRONT", onslaught.getString("shield"));
        assertFalse(onslaught.getBoolean("phase"));
        assertTrue(onslaught.getJSONObject("groupShares").getDouble("ballistic") > 0.5d);
        assertEquals(List.of("tpc"), strings(onslaught.getJSONArray("builtInWeapons")));
        assertTrue(facts.getJSONObject("weapons").has("tpc"));
        assertEquals(4, legion.getInt("bays"));
        assertEquals("Heavy Mauler", heavyMauler.getString("name"));
        assertEquals("ballistic", heavyMauler.getString("group"));
        assertEquals("MEDIUM", heavyMauler.getString("size"));
        assertEquals("Talon", facts.getJSONObject("wings").getJSONObject("talon_wing").getString("name"));
        assertEquals("INTERCEPTOR", facts.getJSONObject("wings").getJSONObject("talon_wing").getString("role"));
    }

    @Test
    void theAnswerNamesTheFactionsAndOfficerSkillsAsTheGameShowsThem() throws Exception {
        assumeTrue(VanillaWeaponData.available());

        JSONObject facts = new JSONObject(new EditorDescriber().respond(HEGEMONY_PLAN_REQUEST));

        assertEquals("Tri-Tachyon", facts.getJSONObject("factionNames").getString("tritachyon"));
        assertEquals("Lion's Guard", facts.getJSONObject("factionNames").getString("lions_guard"));
        assertEquals("Ordnance Expertise", facts.getJSONObject("skillNames").getString("ordnance_expert"));
        assertEquals("Gunnery Implants", facts.getJSONObject("skillNames").getString("gunnery_implants"));
    }

    private static List<String> strings(JSONArray array) throws Exception {
        List<String> strings = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            strings.add(array.getString(index));
        }
        return strings;
    }
}
