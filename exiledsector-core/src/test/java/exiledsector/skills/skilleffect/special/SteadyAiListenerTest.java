package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAIConfig;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SteadyAiListenerTest {

    @Test
    void theShipAiIsMadeSteadyOnceAndReevaluatesItsCircumstances() {
        ShipAIPlugin shipAi = mock(ShipAIPlugin.class);
        ShipAIConfig config = new ShipAIConfig();
        when(shipAi.getConfig()).thenReturn(config);

        assertTrue(SteadyAiListener.makeSteady(shipAi));
        assertEquals(Personalities.STEADY, config.personalityOverride);
        assertFalse(SteadyAiListener.makeSteady(shipAi));
        verify(shipAi, times(1)).forceCircumstanceEvaluation();
    }

    @Test
    void anotherPersonalityOverrideIsKept() {
        ShipAIPlugin shipAi = mock(ShipAIPlugin.class);
        ShipAIConfig config = new ShipAIConfig();
        config.personalityOverride = Personalities.RECKLESS;
        when(shipAi.getConfig()).thenReturn(config);

        assertFalse(SteadyAiListener.makeSteady(shipAi));
        assertEquals(Personalities.RECKLESS, config.personalityOverride);
        verify(shipAi, never()).forceCircumstanceEvaluation();
    }

    @Test
    void onlyAiCoreCaptainsAreMadeSteady() {
        PersonAPI aiCore = mock(PersonAPI.class);
        when(aiCore.isAICore()).thenReturn(true);

        assertTrue(SteadyAiListener.isAiCore(aiCore));
        assertFalse(SteadyAiListener.isAiCore(mock(PersonAPI.class)));
        assertFalse(SteadyAiListener.isAiCore(null));
    }

    @Test
    void shipsWithoutAnAiOrConfigAreLeftAlone() {
        assertFalse(SteadyAiListener.makeSteady(null));
        assertFalse(SteadyAiListener.makeSteady(mock(ShipAIPlugin.class)));
    }
}
