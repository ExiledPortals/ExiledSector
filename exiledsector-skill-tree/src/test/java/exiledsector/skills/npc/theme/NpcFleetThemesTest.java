package exiledsector.skills.npc.theme;

import org.json.JSONArray;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetThemesTest {

    @Test
    void aThemeRowCarriesItsWeightsAndLeans() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders();

        NpcFleetTheme siege = NpcFleetThemes.byId("siege");

        assertEquals(Map.of("hegemony", 3f), siege.factionWeights());
        assertEquals(Map.of("hegemony", 1f), siege.volumeWeights());
        assertEquals(Map.of("patrolLarge", 2f, "patrolMedium", 1f), siege.fleetTypeWeights());
        assertEquals(Map.of("artillery", 3f), siege.roleWeights());
        assertEquals(Map.of("long_range", 2f), siege.weaponBias());
        assertEquals(Map.of("long_range", 1.5f), siege.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), siege.officerSkills());
        assertFalse(siege.allowsSafetyOverrides());
        assertTrue(NpcFleetThemes.byId("raiders").allowsSafetyOverrides());
        assertNull(NpcFleetThemes.byId("unknown"));
    }

    @Test
    void unknownRolesTagsAndVolumesAreDroppedAndRowsWithoutFleetTypesSkipped() throws Exception {
        TestFleetThemes.load(new JSONArray("["
                + "{\"theme\": \"typos\", \"factions\": \"hegemony:1\", \"volumes\": \"hegmony:1; pirate:2\", \"fleet_types\": \"patrolLarge:1\","
                + " \"roles\": \"artilery:3; brawler:1\", \"weapon_bias\": \"longrange:2; strike:1\", \"tree_focus\": \"not_a_tag:1; close_range:1\"},"
                + "{\"theme\": \"nowhere\", \"factions\": \"hegemony:1\", \"fleet_types\": \"\"}]"));

        NpcFleetTheme typos = NpcFleetThemes.byId("typos");

        assertEquals(Map.of("pirate", 2f), typos.volumeWeights());
        assertEquals(Map.of("brawler", 1f), typos.roleWeights());
        assertEquals(Map.of("strike", 1f), typos.weaponBias());
        assertEquals(Map.of("close_range", 1f), typos.treeFocus());
        assertEquals(List.of(typos), NpcFleetThemes.all());
    }

    @Test
    void aListedFactionUsesItsOwnWeightAndOtherFactionsTheirVolumeWeight() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders();
        NpcFleetTheme siege = NpcFleetThemes.byId("siege");

        assertEquals(6f, siege.weightFor("hegemony", "hegemony", "patrolLarge"));
        assertEquals(2f, siege.weightFor("modded_navy", "hegemony", "patrolLarge"));
        assertEquals(0f, siege.weightFor("modded_navy", "pirate", "patrolLarge"));
        assertEquals(0f, siege.weightFor("hegemony", "hegemony", "trade"));
        assertEquals(0f, siege.weightFor("hegemony", "hegemony", null));
    }
}
