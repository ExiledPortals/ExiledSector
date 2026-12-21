package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcTreeFluxFitTest {

    private static final int ORDNANCE_POINTS = 30;
    private static final int DESTROYER_MAX_FLUX_MODS = 20;

    @RegisterExtension
    final TestGame game = new TestGame();

    private static FleetMemberAPI destroyerWithFlux(TestHullSpec hullSpec, int vents, int capacitors) {
        ShipHullSpecAPI builtHullSpec = hullSpec.hullSize(HullSize.DESTROYER).ordnancePoints(ORDNANCE_POINTS).build();
        ShipVariantAPI variant = TestVariant.variant().hullSpec(builtHullSpec).flux(vents, capacitors).build();
        return TestMember.member().variant(variant).build();
    }

    private static void fitAroundTree(FleetMemberAPI member, int treeOp) {
        CampaignFleetAPI fleet = TestFleet.of(member);
        NpcFluxBalance.fitVentsAndCapacitorsAroundTree(fleet, member, treeOp);
    }

    @Test
    void aPhaseHullFillsItsCapacitorsBeforeItsVents() {
        FleetMemberAPI member = destroyerWithFlux(TestHullSpec.hullSpec().phase(), 0, 0);

        fitAroundTree(member, 0);

        assertEquals(DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxCapacitors());
        assertEquals(ORDNANCE_POINTS - DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxVents());
    }

    @Test
    void aPhaseHullMovesTheVentsItWasGivenIntoCapacitors() {
        FleetMemberAPI member = destroyerWithFlux(TestHullSpec.hullSpec().phase(), 12, 4);

        fitAroundTree(member, 6);

        assertEquals(DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxCapacitors());
        assertEquals(ORDNANCE_POINTS - 6 - DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxVents());
    }

    @Test
    void aShieldedHullStillFillsItsVentsFirst() {
        FleetMemberAPI member = destroyerWithFlux(TestHullSpec.hullSpec(), 0, 0);

        fitAroundTree(member, 0);

        assertEquals(DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxVents());
        assertEquals(ORDNANCE_POINTS - DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxCapacitors());
    }

    @Test
    void aPhaseHullOverItsOrdnanceStillGivesBackItsRemainingVentsFirst() {
        FleetMemberAPI member = destroyerWithFlux(TestHullSpec.hullSpec().phase(), 25, 5);

        fitAroundTree(member, 10);

        assertEquals(DESTROYER_MAX_FLUX_MODS, member.getVariant().getNumFluxCapacitors());
        assertEquals(0, member.getVariant().getNumFluxVents());
    }
}
