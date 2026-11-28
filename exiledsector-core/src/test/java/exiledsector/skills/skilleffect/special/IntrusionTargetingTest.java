package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IntrusionTargetingTest {

    @Test
    void largerHullsScoreHigherAsIntrusionTargets() {
        assertEquals(IntrusionTargeting.SIZE_SCORE * 2f, IntrusionTargeting.sizeScore(HullSize.FRIGATE), 1e-6f);
        assertEquals(IntrusionTargeting.SIZE_SCORE * 3f, IntrusionTargeting.sizeScore(HullSize.DESTROYER), 1e-6f);
        assertEquals(IntrusionTargeting.SIZE_SCORE * 5f, IntrusionTargeting.sizeScore(HullSize.CAPITAL_SHIP), 1e-6f);
    }

    @Test
    void aStationCountsAsTargetedWhenOneOfItsModulesIs() {
        ShipAPI station = mock(ShipAPI.class);
        ShipAPI module = mock(ShipAPI.class);
        when(station.getChildModulesCopy()).thenReturn(List.of(module));
        when(module.getChildModulesCopy()).thenReturn(List.of());

        assertTrue(IntrusionTargeting.isOrHolds(station, station));
        assertTrue(IntrusionTargeting.isOrHolds(station, module));
        assertFalse(IntrusionTargeting.isOrHolds(module, station));
        assertFalse(IntrusionTargeting.isOrHolds(station, null));
    }
}
