package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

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

    @Test
    void restoringTheBaselinePausesTheCampaignAgainWhenItWasPausedAtCapture() throws Throwable {
        AtomicBoolean campaignPaused = new AtomicBoolean(true);
        when(game.sector().isPaused()).thenAnswer(call -> campaignPaused.get());
        doAnswer(call -> {
            campaignPaused.set(call.getArgument(0));
            return null;
        }).when(game.sector()).setPaused(anyBoolean());
        game.clock();
        CampaignFleetAPI playerFleet = TestFleet.fleet().player().build();
        LocationAPI fleetLocation = TestMocks.mock(LocationAPI.class);
        when(playerFleet.getContainingLocation()).thenReturn(fleetLocation);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(10f, 20f));
        CargoAPI cargoCopy = TestMocks.mock(CargoAPI.class);
        when(cargoCopy.createCopy()).thenReturn(cargoCopy);
        when(playerFleet.getCargo().createCopy()).thenReturn(cargoCopy);
        when(game.sector().getPlayerFleet()).thenReturn(playerFleet);
        HarnessBaseline baseline = HarnessBaseline.capture(game.sector());
        campaignPaused.set(false);

        baseline.restore(game.sector());

        assertTrue(campaignPaused.get());
        assertTrue(baseline.describe().contains("the campaign paused"), baseline.describe());
    }
}
