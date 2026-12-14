package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFluxImprintTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void forgettingAShipsBalanceDropsOnlyItsImprint() {
        FleetMemberAPI rebuilt = TestMember.member("rebuilt").shipName("ISS Rebuilt").variant(TestVariant.create()).build();
        FleetMemberAPI kept = TestMember.member("kept").shipName("ISS Kept").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(rebuilt, kept);
        NpcFluxImprint imprint = new NpcFluxImprint(1.25f, NpcFluxCosts.UNCHANGED, 2);
        imprint.store(fleet.getMemoryWithoutUpdate(), rebuilt.getId());
        imprint.store(fleet.getMemoryWithoutUpdate(), kept.getId());

        NpcFluxBalance.forgetBalance(fleet, rebuilt);

        assertNull(NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), rebuilt.getId()));
        assertEquals(imprint, NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), kept.getId()));
    }

    @Test
    void twinShipsKeepTheirOwnImprintsWhenTheFleetReordersThem() {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullId("twin_hull").build();
        FleetMemberAPI settled = TestMember.member("settled").shipName("ISS Twin").hullSpec(hullSpec).variant(TestVariant.create()).build();
        FleetMemberAPI unsettled = TestMember.member("unsettled").shipName("ISS Twin").hullSpec(hullSpec).variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(settled, unsettled);
        new NpcFluxImprint(1.25f, NpcFluxCosts.UNCHANGED, 2).store(fleet.getMemoryWithoutUpdate(), settled.getId());

        CampaignFleetAPI reordered = TestFleet.of(unsettled, settled);
        reordered.getMemoryWithoutUpdate().set(NpcFluxImprint.MEMORY_KEY, fleet.getMemoryWithoutUpdate().get(NpcFluxImprint.MEMORY_KEY));

        assertTrue(NpcFluxBalance.hasSettled(reordered, settled));
        assertFalse(NpcFluxBalance.hasSettled(reordered, unsettled));
        NpcFluxBalance.forgetBalance(reordered, unsettled);
        assertTrue(NpcFluxBalance.hasSettled(reordered, settled));
    }

    @Test
    void storingAnImprintDropsImprintsSavedUnderShipNames() {
        FleetMemberAPI member = TestMember.member("member").shipName("ISS Renamed").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(member);
        fleet.getMemoryWithoutUpdate().set(NpcFluxImprint.SHIP_KEYED_MEMORY_KEY, new HashMap<>(Map.of("ISS Renamed|hull#0", "1.0;1.0;1.0;1.0;1.0;0")));
        assertFalse(NpcFluxBalance.hasSettled(fleet, member));

        NpcFluxImprint.NEUTRAL.store(fleet.getMemoryWithoutUpdate(), member.getId());

        assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcFluxImprint.SHIP_KEYED_MEMORY_KEY));
        assertTrue(NpcFluxBalance.hasSettled(fleet, member));
    }
}
