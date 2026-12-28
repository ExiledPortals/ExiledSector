package exiledsector.skills.npc.elitefleet;

import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcElitePlansTest {

    @Test
    void aPlanRowCarriesItsWeightsAndLeans() throws Exception {
        TestElitePlans.loadSiegeAndRaiders();

        NpcElitePlan siege = NpcElitePlans.byId("siege");

        assertEquals(Map.of("hegemony", 3f), siege.factionWeights());
        assertEquals(Map.of("hegemony", 1f), siege.volumeWeights());
        assertEquals(Map.of("hellbore", 2f, "lightmg", 0f), siege.weaponWeights());
        assertEquals(Map.of("artillery", 3f), siege.roleWeights());
        assertEquals(Map.of("long_range", 2f), siege.weaponBias());
        assertEquals(Map.of("long_range", 1.5f), siege.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), siege.officerSkills());
        assertNull(NpcElitePlans.byId("unknown"));
    }

    @Test
    void unknownEntriesAndFractionalWeaponWeightsAreDroppedAndRowsWithoutFactionsSkipped() throws Exception {
        TestElitePlans.load(new JSONArray("["
                + "{\"plan\": \"typos\", \"factions\": \"hegemony:1\", \"volumes\": \"hegmony:1; pirate:2\", \"weapon_weights\": \"gauss:1.5; mark9:2\","
                + " \"roles\": \"artilery:3; brawler:1\", \"weapon_bias\": \"longrange:2; strike:1\", \"tree_focus\": \"not_a_tag:1; close_range:1\"},"
                + "{\"plan\": \"nowhere\", \"factions\": \"\", \"volumes\": \"\"}]"));

        NpcElitePlan typos = NpcElitePlans.byId("typos");

        assertEquals(Map.of("pirate", 2f), typos.volumeWeights());
        assertEquals(Map.of("mark9", 2f), typos.weaponWeights());
        assertEquals(Map.of("brawler", 1f), typos.roleWeights());
        assertEquals(Map.of("strike", 1f), typos.weaponBias());
        assertEquals(Map.of("close_range", 1f), typos.treeFocus());
        assertEquals(List.of(typos), NpcElitePlans.all());
    }

    @Test
    void aListedFactionUsesItsOwnWeightOthersTheirVolumeWeightAndAnyCoversTheOtherMarketFactions() throws Exception {
        TestElitePlans.loadSiegeAndRaiders();
        NpcElitePlan siege = NpcElitePlans.byId("siege");
        NpcElitePlan raiders = NpcElitePlans.byId("raiders");

        assertEquals(3f, siege.weightFor("hegemony", "hegemony", false, null));
        assertEquals(1f, siege.weightFor("modded_navy", "hegemony", false, null));
        assertEquals(0f, siege.weightFor("modded_navy", "pirate", true, null));
        assertEquals(0f, siege.weightFor(null, "hegemony", true, null));
        assertEquals(1f, raiders.weightFor("pirates", "pirate", true, null));
        assertEquals(0.5f, raiders.weightFor("modded_navy", null, true, null));
        assertEquals(0f, raiders.weightFor("modded_drones", null, false, null));
        assertTrue(raiders.rollsForAnyFaction());
        assertFalse(siege.rollsForAnyFaction());
    }

    @Test
    void aPlanRollsForEveryMarketFactionWithinReachOfItsTechWhileListedFactionsKeepTheirWeight() throws Exception {
        TestElitePlans.load(new JSONArray("["
                + "{\"plan\": \"lines\", \"factions\": \"hegemony:3; any:0.25\", \"tech\": \"30\"},"
                + "{\"plan\": \"odd\", \"factions\": \"any:0.5\", \"tech\": \"future\"}]"));
        NpcElitePlan lines = NpcElitePlans.byId("lines");
        float reachEdge = 30f + NpcElitePlan.TECH_REACH;

        assertEquals(30f, lines.techPosition());
        assertEquals(3f, lines.weightFor("hegemony", null, false, 90f));
        assertEquals(NpcElitePlan.TECH_WEIGHT, lines.weightFor("luddic_church", null, true, 15f));
        assertEquals(NpcElitePlan.TECH_WEIGHT, lines.weightFor("persean", null, true, reachEdge));
        assertEquals(0.25f, lines.weightFor("tritachyon", null, true, reachEdge + 1f));
        assertEquals(0.25f, lines.weightFor("unknown_navy", null, true, null));
        assertEquals(0f, lines.weightFor("modded_drones", null, false, 30f));
        assertNull(NpcElitePlans.byId("odd").techPosition());
    }

    @Test
    void aWeaponWeightOfZeroKeepsTheWeaponOut() throws Exception {
        TestElitePlans.loadSiegeAndRaiders();
        NpcElitePlan siege = NpcElitePlans.byId("siege");

        assertTrue(siege.keepsOut("lightmg"));
        assertFalse(siege.keepsOut("hellbore"));
        assertFalse(siege.keepsOut("gauss"));
        assertEquals(2f, siege.weaponWeight("hellbore"));
        assertEquals(0f, siege.weaponWeight("gauss"));
    }
}
