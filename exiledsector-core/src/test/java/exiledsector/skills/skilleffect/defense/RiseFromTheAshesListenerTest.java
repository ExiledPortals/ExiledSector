package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class RiseFromTheAshesListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI ship(String id, Map<String, Float> magnitudes) {
        return TestShip.ship(id).dynamic(magnitudes).build();
    }

    @Test
    void riseFromTheAshesCancelsOneLethalHitPerShipPerBattle() {
        ShipAPI ship = ship("sandgrouse", Map.of(RiseFromTheAshesListener.HULL_PERCENT_KEY, 25f,
                RiseFromTheAshesListener.DAMAGE_TAKEN_PERCENT_KEY, -50f));
        when(ship.getFleetMemberId()).thenReturn("member_7");
        when(ship.getMaxHitpoints()).thenReturn(2000f);
        when(ship.getHitpoints()).thenReturn(100f);
        RiseFromTheAshesListener listener = new RiseFromTheAshesListener(ship);

        assertTrue(listener.saveFromLethalHit(ship, 300f));
        verify(ship).setHitpoints(500f);
        assertEquals(0.5f, ship.getMutableStats().getHullDamageTakenMult().getMultStatMod("exiledSector_riseFromTheAshes_sandgrouse").getValue(), 1e-4f);
        assertTrue(listener.rising());
        assertTrue(game.engine().getCustomData().containsKey("exiledSector_riseFromTheAshesUsed_member_7"));

        assertFalse(new RiseFromTheAshesListener(ship).saveFromLethalHit(ship, 300f));

        listener.advance(RiseFromTheAshesListener.DURATION_SECONDS + 0.1f);
        assertFalse(listener.rising());
        assertNull(ship.getMutableStats().getHullDamageTakenMult().getMultStatMod("exiledSector_riseFromTheAshes_sandgrouse"));
        verify(ship, never()).setJitterUnder(Mockito.any(), Mockito.any(), anyFloat(), anyInt(), anyFloat(), anyFloat());
    }
}
