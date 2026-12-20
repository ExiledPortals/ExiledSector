package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WingSpecEditTest {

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
