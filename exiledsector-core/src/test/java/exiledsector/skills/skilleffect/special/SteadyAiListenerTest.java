package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAIConfig;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SteadyAiListenerTest {

    @Test
    void theShipAiIsMadeSteadyOnceAndReevaluatesItsCircumstances() {
        ShipAIPlugin shipAi = mock(ShipAIPlugin.class);
        ShipAIConfig config = new ShipAIConfig();
        config.personalityOverride = Personalities.RECKLESS;
        when(shipAi.getConfig()).thenReturn(config);

        assertTrue(SteadyAiListener.makeSteady(shipAi));
        assertEquals(Personalities.STEADY, config.personalityOverride);
        assertFalse(SteadyAiListener.makeSteady(shipAi));
        verify(shipAi, times(1)).forceCircumstanceEvaluation();
    }

    @Test
    void shipsWithoutAnAiOrConfigAreLeftAlone() {
        assertFalse(SteadyAiListener.makeSteady(null));
        assertFalse(SteadyAiListener.makeSteady(mock(ShipAIPlugin.class)));
    }
}
