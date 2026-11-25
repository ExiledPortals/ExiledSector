package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UndershieldFallbackListenerTest {

    private static ShipAPI ship(float pool) {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getMutableStats().getDynamic().getValue(UndershieldFallbackListener.ABSORBED_DAMAGE_KEY, 0f)).thenReturn(pool);
        return ship;
    }

    private static DamageAPI hit(float amount) {
        DamageAPI damage = mock(DamageAPI.class, RETURNS_DEEP_STUBS);
        when(damage.getDamage()).thenReturn(amount);
        return damage;
    }

    private static String take(DamageTakenModifier listener, ShipAPI ship, DamageAPI damage) {
        return listener.modifyDamageTaken(null, ship, damage, new Vector2f(), false);
    }

    @Test
    void absorbsDamageUntilThePoolRunsOutDuringOneOverload() {
        ShipAPI ship = ship(1000f);
        when(ship.getFluxTracker().isOverloaded()).thenReturn(true);
        UndershieldFallbackListener listener = new UndershieldFallbackListener(ship);
        listener.advance(0.1f);

        DamageAPI first = hit(800f);
        take(listener, ship, first);
        verify(first.getModifier()).modifyMult(anyString(), eq(0f));

        DamageAPI second = hit(400f);
        take(listener, ship, second);
        verify(second.getModifier()).modifyMult(anyString(), eq(0.5f));

        DamageAPI third = hit(400f);
        assertNull(take(listener, ship, third));
        verify(third.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void thePoolRefillsOnlyWhenANewOverloadStarts() {
        ShipAPI ship = ship(1000f);
        when(ship.getFluxTracker().isOverloaded()).thenReturn(true);
        UndershieldFallbackListener listener = new UndershieldFallbackListener(ship);
        listener.advance(0.1f);
        take(listener, ship, hit(600f));
        listener.advance(0.1f);
        assertEquals(400f, listener.poolLeft(), 1e-4f);

        when(ship.getFluxTracker().isOverloaded()).thenReturn(false);
        listener.advance(0.1f);
        assertEquals(0f, listener.poolLeft(), 1e-4f);
        assertNull(take(listener, ship, hit(100f)));

        when(ship.getFluxTracker().isOverloaded()).thenReturn(true);
        listener.advance(0.1f);
        assertEquals(1000f, listener.poolLeft(), 1e-4f);
    }
}
