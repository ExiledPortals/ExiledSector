package exiledsector.compat;

import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AbsoluteMovementCompatTest {

    @Test
    void absoluteMovementIsHeldOffOnlyWhileTheAiFliesThePlayerShip() {
        ShipAPI autopiloted = mock(ShipAPI.class);
        when(autopiloted.getShipAI()).thenReturn(mock(ShipAIPlugin.class));
        ShipAPI flownByHand = mock(ShipAPI.class);

        assertTrue(AbsoluteMovementCompat.aiFliesPlayerShip(autopiloted));
        assertFalse(AbsoluteMovementCompat.aiFliesPlayerShip(flownByHand));
        assertFalse(AbsoluteMovementCompat.aiFliesPlayerShip(null));
    }
}
