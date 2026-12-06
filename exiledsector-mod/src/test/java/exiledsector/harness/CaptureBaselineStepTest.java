package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaptureBaselineStepTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void whileTheSaveIsStillLoadingTheStepWaitsWithoutCapturing() throws Throwable {
        game.global().when(Global::getCurrentState).thenReturn(GameState.TITLE);
        SuiteSteps.Baseline baseline = new SuiteSteps.Baseline();

        StepOutcome outcome = new SuiteSteps.CaptureBaselineStep(baseline).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertFalse(outcome.finished());
        assertNull(baseline.captured());
    }

    @Test
    void inCombatTheStepFails() throws Throwable {
        game.global().when(Global::getCurrentState).thenReturn(GameState.COMBAT);

        StepOutcome outcome = new SuiteSteps.CaptureBaselineStep(new SuiteSteps.Baseline()).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertTrue(outcome.finished());
        assertFalse(outcome.passed());
        assertEquals("captureBaseline only works in the campaign", outcome.detail());
    }
}
