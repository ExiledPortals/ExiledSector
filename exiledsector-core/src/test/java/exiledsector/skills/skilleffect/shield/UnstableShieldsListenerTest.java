package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnstableShieldsListenerTest {

    private final float[] battleSeconds = {0f};

    private static ShipAPI ship(ShieldAPI shield, Map<String, Float> magnitudes) {
        ShipAPI ship = CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).id("aegis").dynamic(magnitudes).alive()
                .at(new Vector2f()).build();
        when(ship.getShield()).thenReturn(shield);
        return ship;
    }

    private MockedStatic<Global> battleClock() {
        CombatEngineAPI engine = mock(CombatEngineAPI.class);
        when(engine.getTotalElapsedTime(false)).thenAnswer(call -> battleSeconds[0]);
        MockedStatic<Global> global = mockStatic(Global.class);
        global.when(Global::getCombatEngine).thenReturn(engine);
        return global;
    }

    private void advance(UnstableShieldsListener listener, float seconds) {
        battleSeconds[0] += seconds;
        listener.advance(seconds);
    }

    @Test
    void chargedShieldsTakeLessDamageAndFullyUnstableOnesTakeMore() {
        assertEquals(0.7f, UnstableShieldsListener.damageTakenMult(-30f, 0f), 1e-5f);
        assertEquals(1.3f, UnstableShieldsListener.damageTakenMult(-30f, 1f), 1e-5f);
        assertEquals(0.8f, UnstableShieldsListener.damageTakenMult(-20f, 0f), 1e-5f);
        assertEquals(1.4f, UnstableShieldsListener.damageTakenMult(-20f, 1f), 1e-5f);
    }

    @Test
    void instabilityBuildsAfterTheHoldAndFadesAfterTheDelay() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        try (MockedStatic<Global> ignored = battleClock()) {
            when(shield.isOn()).thenReturn(true);
            advance(listener, 3f);
            assertEquals(0f, listener.instability());
            advance(listener, 4.5f);
            assertEquals(0.5f, listener.instability(), 1e-5f);

            when(shield.isOn()).thenReturn(false);
            when(shield.isOff()).thenReturn(true);
            advance(listener, 3f);
            assertEquals(0.5f, listener.instability(), 1e-5f);
            advance(listener, 1.5f);
            assertEquals(0.25f, listener.instability(), 1e-5f);
        }
        verify(ship.getMutableStats().getShieldAbsorptionMult()).modifyMult(org.mockito.ArgumentMatchers.eq("exiledSector_unstableShields_aegis"),
                eq(0.85f, 1e-5f));
    }

    @Test
    void theHoldIsTimedOnTheBattleClockRatherThanTheShipsOwnTime() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -30f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        try (MockedStatic<Global> ignored = battleClock()) {
            when(shield.isOn()).thenReturn(true);
            battleSeconds[0] = 5f;
            listener.advance(0.9f);
        }
        assertTrue(listener.instability() > 0f);
    }

    @Test
    void steadyShieldsHoldLongerAndRecoverSooner() {
        ShieldAPI shield = mock(ShieldAPI.class);
        ShipAPI ship = ship(shield, Map.of(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, -20f, UnstableShieldsListener.STEADY_FLAG_KEY, 1f));
        UnstableShieldsListener listener = new UnstableShieldsListener(ship);
        try (MockedStatic<Global> ignored = battleClock()) {
            when(shield.isOn()).thenReturn(true);
            advance(listener, 4f);
            assertEquals(0f, listener.instability());
            advance(listener, 6f);
            assertEquals(0.5f, listener.instability(), 1e-5f);

            when(shield.isOn()).thenReturn(false);
            when(shield.isOff()).thenReturn(true);
            advance(listener, 2f);
            advance(listener, 1f);
            assertEquals(0.25f, listener.instability(), 1e-5f);
        }
    }
}
