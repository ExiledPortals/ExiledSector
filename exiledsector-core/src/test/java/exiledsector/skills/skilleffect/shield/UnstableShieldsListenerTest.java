package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class UnstableShieldsListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static ShipAPI ship(ShieldAPI shield, Map<String, Float> magnitudes) {
        ShipAPI ship = TestShip.ship("aegis").dynamic(magnitudes)
                .build();
        when(ship.getShield()).thenReturn(shield);
        return ship;
    }

    private static float absorptionMult(ShipAPI ship) {
        return ship.getMutableStats().getShieldAbsorptionMult().getMultStatMod("exiledSector_unstableShields_aegis").getValue();
    }

    private static ShipwideAIFlags aiPilot(ShipAPI ship) {
        ShipAIPlugin pilot = mock(ShipAIPlugin.class);
        ShipwideAIFlags flags = mock(ShipwideAIFlags.class);
        when(pilot.getAIFlags()).thenReturn(flags);
        when(ship.getShipAI()).thenReturn(pilot);
        return flags;
    }

    private static ShieldAPI raisedShield() {
        ShieldAPI shield = mock(ShieldAPI.class);
        when(shield.isOn()).thenReturn(true);
        return shield;
    }

    private static ShieldAPI loweredShield() {
        ShieldAPI shield = mock(ShieldAPI.class);
        when(shield.isOff()).thenReturn(true);
        return shield;
    }

    private void advance(UnstableShieldsListener listener, float seconds) {
        game.combat().advance(seconds);
        listener.advance(seconds);
    }

    @Test
    void chargedShieldsTakeLessDamageAndFullyUnstableOnesTakeMore() {
        float swing = UnstableShieldsListener.INSTABILITY_SWING_PERCENT;
        assertEquals(0.7f, UnstableShieldsListener.damageTakenMult(-30f, 0f), 1e-5f);
        assertEquals(1f + (swing - 30f) / 100f, UnstableShieldsListener.damageTakenMult(-30f, 1f), 1e-5f);
        assertEquals(0.8f, UnstableShieldsListener.damageTakenMult(-20f, 0f), 1e-5f);
        assertEquals(1f + (swing - 20f) / 100f, UnstableShieldsListener.damageTakenMult(-20f, 1f), 1e-5f);
    }

    @Test
    void instabilityBuildsAfterTheHoldAndFadesAfterTheDelay() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        UnstableShieldsListener.Timings timings = UnstableShieldsListener.UNSTEADY;
        when(shield.isOn()).thenReturn(true);
        advance(listener, timings.holdSeconds());
        assertEquals(0.7f, absorptionMult(ship), 1e-5f);
        advance(listener, timings.destabiliseSeconds() / 2f);
        assertEquals(UnstableShieldsListener.damageTakenMult(-30f, 0.5f), absorptionMult(ship), 1e-5f);

        when(shield.isOn()).thenReturn(false);
        when(shield.isOff()).thenReturn(true);
        advance(listener, timings.recoveryDelaySeconds());
        assertEquals(UnstableShieldsListener.damageTakenMult(-30f, 0.5f), absorptionMult(ship), 1e-5f);
        advance(listener, timings.recoverySeconds() / 4f);
        assertEquals(UnstableShieldsListener.damageTakenMult(-30f, 0.25f), absorptionMult(ship), 1e-5f);
    }

    @Test
    void theHoldIsTimedOnTheBattleClockRatherThanTheShipsOwnTime() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        when(shield.isOn()).thenReturn(true);
        game.combat().elapsed(5f);
        listener.advance(0.9f);
        assertTrue(absorptionMult(ship) > 0.7f);
    }

    @Test
    void steadyShieldsHoldLongerAndRecoverSooner() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -20f, UnstableShieldsListener.STEADY_FLAG_KEY, 1f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        UnstableShieldsListener.Timings steady = UnstableShieldsListener.STEADY;
        UnstableShieldsListener.Timings unsteady = UnstableShieldsListener.UNSTEADY;
        assertTrue(steady.holdSeconds() > unsteady.holdSeconds());
        assertTrue(steady.recoveryDelaySeconds() < unsteady.recoveryDelaySeconds());
        when(shield.isOn()).thenReturn(true);
        advance(listener, steady.holdSeconds());
        assertEquals(0.8f, absorptionMult(ship), 1e-5f);
        advance(listener, steady.destabiliseSeconds() / 2f);
        assertEquals(UnstableShieldsListener.damageTakenMult(-20f, 0.5f), absorptionMult(ship), 1e-5f);

        when(shield.isOn()).thenReturn(false);
        when(shield.isOff()).thenReturn(true);
        advance(listener, steady.recoveryDelaySeconds());
        advance(listener, steady.recoverySeconds() / 4f);
        assertEquals(UnstableShieldsListener.damageTakenMult(-20f, 0.25f), absorptionMult(ship), 1e-5f);
    }

    @Test
    void anAiShipLowersItsShieldOnceTheHoldRunsOutWithNothingIncoming() {
        ShieldAPI shield = raisedShield();
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        aiPilot(ship);
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);

        advance(listener, UnstableShieldsListener.UNSTEADY.holdSeconds() + 0.5f);

        verify(shield).toggleOff();
        verify(ship).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
    }

    @Test
    void anAiShipKeepsItsShieldUpWithinTheHold() {
        ShieldAPI shield = raisedShield();
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        aiPilot(ship);
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);

        advance(listener, UnstableShieldsListener.UNSTEADY.holdSeconds() - 0.5f);

        verify(shield, never()).toggleOff();
        verify(ship, never()).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
    }

    @Test
    void anAiShipKeepsItsShieldUpPastTheHoldWhileDamageIsIncoming() {
        ShieldAPI shield = raisedShield();
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        when(aiPilot(ship).hasFlag(AIFlags.HAS_INCOMING_DAMAGE)).thenReturn(true);
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);

        advance(listener, UnstableShieldsListener.UNSTEADY.holdSeconds() + 0.5f);

        verify(shield, never()).toggleOff();
        verify(ship, never()).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
    }

    @Test
    void aManuallyFlownShipIsNeverCycled() {
        ShieldAPI shield = raisedShield();
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);

        advance(listener, UnstableShieldsListener.UNSTEADY.holdSeconds() + 0.5f);
        when(shield.isOn()).thenReturn(false);
        when(shield.isOff()).thenReturn(true);
        advance(listener, 0.5f);

        verify(shield, never()).toggleOff();
        verify(ship, never()).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
    }

    @Test
    void anAiShipIsKeptFromRaisingItsShieldOnlyWhileNothingIsIncoming() {
        ShieldAPI shield = loweredShield();
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        ShipwideAIFlags flags = aiPilot(ship);
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);

        advance(listener, 0.5f);
        verify(ship).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);

        when(flags.hasFlag(AIFlags.HAS_INCOMING_DAMAGE)).thenReturn(true);
        advance(listener, 0.5f);
        verify(ship, times(1)).blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
        verify(shield, never()).toggleOff();
    }
}