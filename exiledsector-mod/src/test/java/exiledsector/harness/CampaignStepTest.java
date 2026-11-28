package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CampaignStepTest {

    private static final class CountingStep extends CampaignStep {

        private final List<Integer> advancedFrames = new ArrayList<>();

        @Override
        public String name() {
            return "counting 3 frames";
        }

        @Override
        protected StepOutcome advanceInCampaign(StepContext context) {
            advancedFrames.add(context.frame());
            return StepOutcome.running("frame " + context.frame());
        }
    }

    private MockedStatic<Global> global;

    @BeforeEach
    void mockTheGame() {
        global = Mockito.mockStatic(Global.class);
    }

    @AfterEach
    void releaseTheGame() {
        global.close();
    }

    @Test
    void outsideTheCampaignTheStepFailsUnderItsFullNameWithoutAdvancing() throws Throwable {
        global.when(Global::getCurrentState).thenReturn(GameState.COMBAT);
        CountingStep step = new CountingStep();

        StepOutcome outcome = step.advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertTrue(outcome.finished());
        assertFalse(outcome.passed());
        assertEquals("counting 3 frames only works in the campaign", outcome.detail());
        assertTrue(step.advancedFrames.isEmpty());
    }

    @Test
    void inTheCampaignEveryFrameAdvancesTheStep() throws Throwable {
        global.when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        CountingStep step = new CountingStep();
        HarnessLog log = new HarnessLog();

        step.advance(HarnessStepsTest.context(log, 0, 0f));
        StepOutcome secondFrame = step.advance(HarnessStepsTest.context(log, 1, 0f));

        assertEquals(List.of(0, 1), step.advancedFrames);
        assertEquals("frame 1", secondFrame.detail());
    }

    @Test
    void leavingTheCampaignMidStepFailsTheNextFrame() throws Throwable {
        global.when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        CountingStep step = new CountingStep();
        HarnessLog log = new HarnessLog();

        step.advance(HarnessStepsTest.context(log, 0, 0f));
        global.when(Global::getCurrentState).thenReturn(GameState.TITLE);
        StepOutcome afterLeaving = step.advance(HarnessStepsTest.context(log, 1, 0f));

        assertFalse(afterLeaving.passed());
        assertTrue(afterLeaving.finished());
        assertEquals(List.of(0), step.advancedFrames);
    }
}
