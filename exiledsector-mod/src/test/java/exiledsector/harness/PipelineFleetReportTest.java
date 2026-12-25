package exiledsector.harness;

import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantRecord;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcShipGrants;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PipelineFleetReportTest {

    private static final String MEMBER_ID = "member_1";

    private static NpcGrantRecord grants() {
        SkillEffect critChance = mock(SkillEffect.class);
        when(critChance.name()).thenReturn("CRITICAL_STRIKE_CHANCE_FLAT");
        NpcGrantOrigin volume = new NpcGrantOrigin("skillTree", "volume_hegemony", "volume", true);
        NpcGrantOrigin elite = new NpcGrantOrigin("skillTree", "elite", "elite", false);
        NpcGrantSet volumeGrants = new NpcGrantSet(volume, new NpcShipGrants(List.of("pride"), Map.of(), List.of(), false),
                Map.of(MEMBER_ID, new NpcShipGrants(List.of("steel_will"), Map.of(), List.of(), false), "member_2",
                        new NpcShipGrants(List.of("other_ship_node"), Map.of(), List.of(), false)));
        NpcGrantSet eliteGrants = new NpcGrantSet(elite, NpcShipGrants.NONE,
                Map.of(MEMBER_ID, new NpcShipGrants(List.of("elite_node"), Map.of(critChance, 15f), List.of("aura_item"), true)));
        return new NpcGrantRecord(List.of(volumeGrants, eliteGrants));
    }

    @Test
    void onlyTreeNodeGrantsForThatShipBecomeTreeNodes() {
        assertEquals(List.of("pride", "steel_will"), PipelineFleetReport.treeNodeGrantIds(grants(), MEMBER_ID));
        assertEquals(List.of("pride"), PipelineFleetReport.treeNodeGrantIds(grants(), "member_3"));
    }

    @Test
    void grantsAPlayerShipCantShowAreListedByOrigin() {
        assertEquals(List.of("elite node elite_node", "elite CRITICAL_STRIKE_CHANCE_FLAT 15.0", "elite aura aura_item", "elite elite boost"),
                PipelineFleetReport.unshownGrants(grants(), MEMBER_ID));
        assertEquals(List.of(), PipelineFleetReport.unshownGrants(grants(), "member_3"));
    }

    @Test
    void theGrantJsonSkipsOriginsThatGiveTheShipNothing() throws JSONException {
        JSONObject grantsByOrigin = PipelineFleetReport.grants(grants(), "member_2");

        assertEquals("other_ship_node", grantsByOrigin.getJSONObject("volume_hegemony").getJSONArray("nodes").getString(1));
        assertFalse(grantsByOrigin.has("elite"));
    }
}
