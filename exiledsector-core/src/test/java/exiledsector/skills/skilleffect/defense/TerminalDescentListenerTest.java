package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class TerminalDescentListenerTest {

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    @Test
    void terminalDescentEntersBelowTheEntryHullLevelAndLeavesOnlyAboveTheHigherExitLevel() {
        float enter = TerminalDescentListener.ENTER_BELOW_HULL_FRACTION;
        float leave = TerminalDescentListener.LEAVE_ABOVE_HULL_FRACTION;
        float between = (enter + leave) / 2f;
        assertFalse(TerminalDescentListener.nextDescentState(false, between));
        assertTrue(TerminalDescentListener.nextDescentState(false, enter - 0.05f));
        assertTrue(TerminalDescentListener.nextDescentState(true, between));
        assertTrue(TerminalDescentListener.nextDescentState(true, leave));
        assertFalse(TerminalDescentListener.nextDescentState(true, leave + 0.01f));
    }

    @Test
    void terminalDescentAppliesItsPackageAndBlocksVentingWhileActive() {
        ShipAPI ship = ship("nightmare", 0, Map.of(TerminalDescentListener.HULL_DAMAGE_TAKEN_MULT_KEY, -25f,
                TerminalDescentListener.FLUX_DISSIPATION_PERCENT_KEY, 17f, TerminalDescentListener.SYSTEM_REGEN_PERCENT_KEY, 17f,
                TerminalDescentListener.SHIELD_DAMAGE_TAKEN_PERCENT_KEY, 10f));
        float[] hull = {1000f};
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getHitpoints()).thenAnswer(call -> hull[0]);
        TerminalDescentListener descent = new TerminalDescentListener(ship);
        MutableShipStatsAPI stats = ship.getMutableStats();
        String modId = "exiledSector_terminalDescent_nightmare";

        descent.advance(0.1f);
        verify(ship, never()).blockCommandForOneFrame(ShipCommand.VENT_FLUX);

        hull[0] = 200f;
        descent.advance(0.1f);
        descent.advance(0.1f);
        assertEquals(0.75f, stats.getHullDamageTakenMult().getMultStatMod(modId).getValue(), 1e-4f);
        assertEquals(17f, stats.getFluxDissipation().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(17f, stats.getSystemRegenBonus().getPercentBonus(modId).getValue(), 1e-4f);
        assertEquals(10f, stats.getShieldDamageTakenMult().getPercentStatMod(modId).getValue(), 1e-4f);
        assertEquals(0f, stats.getPeakCRDuration().getMultBonus(modId).getValue(), 1e-4f);
        verify(ship, times(2)).blockCommandForOneFrame(ShipCommand.VENT_FLUX);

        hull[0] = 450f;
        descent.advance(0.1f);
        verify(ship, times(2)).blockCommandForOneFrame(ShipCommand.VENT_FLUX);
        assertNull(stats.getPeakCRDuration().getMultBonus(modId));
    }

    @Test
    void terminalDescentWaitsForTheHullToDropDuringTheBattle() {
        ShipAPI ship = ship("battered", 0, Map.of(TerminalDescentListener.HULL_DAMAGE_TAKEN_MULT_KEY, -25f));
        float[] hull = {200f};
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getHitpoints()).thenAnswer(call -> hull[0]);
        TerminalDescentListener descent = new TerminalDescentListener(ship);

        descent.advance(0.1f);
        verify(ship, never()).blockCommandForOneFrame(ShipCommand.VENT_FLUX);

        hull[0] = 300f;
        descent.advance(0.1f);
        hull[0] = 200f;
        descent.advance(0.1f);
        verify(ship).blockCommandForOneFrame(ShipCommand.VENT_FLUX);
    }

    @Test
    void terminalDescentStopsAVentAlreadyRunning() {
        ShipAPI ship = ship("venting", 0, Map.of(TerminalDescentListener.HULL_DAMAGE_TAKEN_MULT_KEY, -25f));
        float[] hull = {1000f};
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getHitpoints()).thenAnswer(call -> hull[0]);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.isVenting()).thenReturn(true);
        when(ship.getFluxTracker()).thenReturn(flux);
        TerminalDescentListener descent = new TerminalDescentListener(ship);

        descent.advance(0.1f);
        hull[0] = 100f;
        descent.advance(0.1f);

        verify(flux).stopVenting();
    }
}
