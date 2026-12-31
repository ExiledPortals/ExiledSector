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

        assertEquals(10f, siege.techPosition());
        assertEquals(Map.of("hellbore", 2f, "lightmg", 0f), siege.weaponWeights());
        assertEquals(Map.of("artillery", 3f), siege.roleWeights());
        assertEquals(Map.of("long_range", 2f), siege.weaponBias());
        assertEquals(Map.of("long_range", 1.5f), siege.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), siege.officerSkills());
        assertNull(NpcElitePlans.byId("unknown"));
    }

    @Test
    void unknownEntriesAndFractionalWeaponWeightsAreDroppedAndRowsWithoutAValidTechSkipped() throws Exception {
        TestElitePlans.load(new JSONArray("["
                + "{\"plan\": \"typos\", \"tech\": \"50\", \"weapon_weights\": \"gauss:1.5; mark9:2\","
                + " \"roles\": \"artilery:3; brawler:1\", \"weapon_bias\": \"longrange:2; strike:1\", \"tree_focus\": \"not_a_tag:1; close_range:1\"},"
                + "{\"plan\": \"wordy\", \"tech\": \"future\"}, {\"plan\": \"beyond\", \"tech\": \"140\"}, {\"plan\": \"nowhere\"}]"));

        NpcElitePlan typos = NpcElitePlans.byId("typos");

        assertEquals(Map.of("mark9", 2f), typos.weaponWeights());
        assertEquals(Map.of("brawler", 1f), typos.roleWeights());
        assertEquals(Map.of("strike", 1f), typos.weaponBias());
        assertEquals(Map.of("close_range", 1f), typos.treeFocus());
        assertEquals(List.of(typos), NpcElitePlans.all());
    }

    @Test
    void aPlanReachesOnlyTheFactionsNearItsTech() throws Exception {
        TestElitePlans.load(new JSONArray("[{\"plan\": \"lines\", \"tech\": \"30\"}]"));
        NpcElitePlan lines = NpcElitePlans.byId("lines");

        float highestReach = 30f + NpcElitePlan.TECH_REACH;
        float lowestReach = 30f - NpcElitePlan.TECH_REACH;

        assertTrue(lines.reaches(highestReach));
        assertFalse(lines.reaches(highestReach + 1f));
        assertTrue(lines.reaches(lowestReach));
        assertFalse(lines.reaches(lowestReach - 1f));
        assertFalse(lines.reaches(null));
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
