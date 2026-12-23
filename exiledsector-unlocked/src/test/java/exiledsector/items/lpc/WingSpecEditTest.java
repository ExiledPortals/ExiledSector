package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class WingSpecEditTest {

    final TestGame game = TestGame.inCampaign();

    @Test
    void refitTimeOrdnanceCostAndFightersChangeTheSpecWithoutTakingTheCostBelowOne() {
        FakeWingSpec spec = FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR).costing(2f);
        WingSpecEdit edit = new WingSpecEdit(spec);

        edit.shortenRefitTime(10f);
        edit.shortenRefitTime(10f);
        edit.lowerOrdnancePointCost(3f);
        edit.addFighters(1f);

        assertEquals(8.1f, spec.getRefitTime(), 1e-4f);
        assertEquals(1f, spec.getOpCost(null));
        assertEquals(4, spec.getNumFighters());
    }

    @Test
    void aWingAlreadyBelowOnePointKeepsItsCost() {
        FakeWingSpec spec = FakeWingSpec.wing("free_wing", WingRole.SUPPORT).costing(0f);

        new WingSpecEdit(spec).lowerOrdnancePointCost(2f);

        assertEquals(0f, spec.getOpCost(null));
    }

    @Test
    void anExtraOrdnancePointCostRaisesTheCostAboveTheBase() {
        FakeWingSpec spec = FakeWingSpec.wing("trident_wing", WingRole.BOMBER).costing(20f);

        new WingSpecEdit(spec).raiseOrdnancePointCost(2f);

        assertEquals(22f, spec.getOpCost(null));
    }

    @Test
    void aShipSystemGoesOnTheLpcsOwnFighterHull() {
        ShipHullSpecAPI privateHull = TestHullSpec.hullSpec("trident").hullSize(HullSize.FIGHTER).build();
        FakeWingSpec spec = FakeWingSpec.wing("trident_wing", WingRole.BOMBER);
        spec.setVariantId(PrivateFighters.ID_PREFIX + "lpc1");
        spec.withVariant(TestVariant.variant().hullVariantId(PrivateFighters.ID_PREFIX + "lpc1").hullSpec(privateHull).build());

        UnlockedLpcModifier.UNLOCKED_LPC_BURN_DRIVE.applyTo(new WingSpecEdit(spec), 1f);

        verify(privateHull).setShipSystemId(UnlockedLpcModifier.BURN_DRIVE_SYSTEM_ID);
    }

    @Test
    void aShipSystemNeverReachesTheGamesSharedFighterHull() {
        FakeWingSpec spec = FakeWingSpec.wing("trident_wing", WingRole.BOMBER);

        new WingSpecEdit(spec).giveShipSystem(UnlockedLpcModifier.BURN_DRIVE_SYSTEM_ID);

        verify(spec.getVariant().getHullSpec(), never()).setShipSystemId(anyString());
    }

    @Test
    void theBurnDriveLinesReadAsDesigned() {
        assertEquals("Strikecraft have the Burn Drive ship system.", UnlockedLpcModifier.UNLOCKED_LPC_BURN_DRIVE.description(1f).plain());
        assertEquals("+2 to ordnance point cost.", UnlockedLpcModifier.UNLOCKED_LPC_EXTRA_ORDNANCE_POINT_COST_FLAT.description(2f).plain());
    }

    @Test
    void percentRangeJoinsTheCarriersIncreasesAndTheWeaponRangeShareAddsToIt() {
        WingSpecEdit edit = new WingSpecEdit(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR));
        edit.addRange(400f);
        edit.raiseRange(10f);
        edit.shareCarrierWeaponRange(50f);
        MutableShipStatsAPI carrierStats = TestStats.create();
        StatBonus engagementRange = carrierStats.getFighterWingRange();
        engagementRange.modifyPercent("carrier", 25f);
        carrierStats.getBallisticWeaponRangeBonus().modifyPercent("carrier", 20f);

        WingSpecEdit.WingRange wingRange = edit.range();

        assertEquals(4400f, wingRange.baseRange());
        assertEquals(4400f * (125f + 10f + 10f) / 125f, wingRange.rangeFor(carrierStats), 0.01f);
        assertEquals(4400f * 145f / 100f, engagementRange.computeEffective(wingRange.rangeFor(carrierStats)), 0.01f);
    }

    @Test
    void aFlatRangeAloneNeedsNoCarrierRescale() {
        WingSpecEdit edit = new WingSpecEdit(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR));
        edit.addRange(200f);

        assertFalse(edit.range().rescales());
        assertEquals(4200f, edit.range().rangeFor(null));
    }
}
