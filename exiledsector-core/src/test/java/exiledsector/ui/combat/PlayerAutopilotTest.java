package exiledsector.ui.combat;

import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlayerAutopilotTest {

    @Test
    void onlyAPilotedShipWithoutAnAiNeedsTheAutopilotTurnedOn() {
        ShipAPI manual = mock(ShipAPI.class);
        ShipAPI onAutopilot = mock(ShipAPI.class);
        when(onAutopilot.getShipAI()).thenReturn(mock(ShipAIPlugin.class));
        ShipAPI shuttle = mock(ShipAPI.class);
        when(shuttle.isShuttlePod()).thenReturn(true);
        ShipAPI wreck = mock(ShipAPI.class);
        when(wreck.isHulk()).thenReturn(true);

        assertTrue(PlayerAutopilot.needsAutopilot(manual));
        assertFalse(PlayerAutopilot.needsAutopilot(onAutopilot));
        assertFalse(PlayerAutopilot.needsAutopilot(shuttle));
        assertFalse(PlayerAutopilot.needsAutopilot(wreck));
        assertFalse(PlayerAutopilot.needsAutopilot(null));
    }
}
