package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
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

    private void campaignReadyToCapture() {
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        game.clock();
        CampaignFleetAPI playerFleet = TestFleet.fleet().player().build();
        LocationAPI fleetLocation = TestMocks.mock(LocationAPI.class);
        when(playerFleet.getContainingLocation()).thenReturn(fleetLocation);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(10f, 20f));
        CargoAPI cargoCopy = TestMocks.mock(CargoAPI.class);
        when(cargoCopy.createCopy()).thenReturn(cargoCopy);
        when(playerFleet.getCargo().createCopy()).thenReturn(cargoCopy);
        when(game.sector().getPlayerFleet()).thenReturn(playerFleet);
    }

    private List<CustomCampaignEntityAPI> lunaLibHyperspace() {
        game.enableMods(SuiteSteps.LUNALIB_MOD_ID);
        List<CustomCampaignEntityAPI> hyperspaceEntities = new ArrayList<>();
        LocationAPI hyperspace = TestMocks.mock(LocationAPI.class);
        when(hyperspace.getCustomEntities()).thenAnswer(call -> new ArrayList<>(hyperspaceEntities));
        when(game.sector().getHyperspace()).thenReturn(hyperspace);
        return hyperspaceEntities;
    }

    @Test
    void theBaselineWaitsForLunaLibToAddItsCampaignRendererToHyperspace() throws Throwable {
        campaignReadyToCapture();
        List<CustomCampaignEntityAPI> hyperspaceEntities = lunaLibHyperspace();
        SuiteSteps.Baseline baseline = new SuiteSteps.Baseline();
        SuiteSteps.CaptureBaselineStep step = new SuiteSteps.CaptureBaselineStep(baseline);

        StepOutcome waiting = step.advance(HarnessStepsTest.context(new HarnessLog(), 0, 1f));
        HarnessBaseline capturedWhileWaiting = baseline.captured();
        CustomCampaignEntityAPI renderer = TestMocks.mock(CustomCampaignEntityAPI.class);
        when(renderer.getCustomEntityType()).thenReturn(SuiteSteps.LUNA_RENDERER_ENTITY_TYPE);
        hyperspaceEntities.add(renderer);
        StepOutcome captured = step.advance(HarnessStepsTest.context(new HarnessLog(), 1, 2f));

        assertFalse(waiting.finished());
        assertNull(capturedWhileWaiting);
        assertTrue(captured.passed(), captured.detail());
        assertFalse(captured.detail().contains("LunaLib"), captured.detail());
    }

    @Test
    void theBaselineIsTakenAnywayWhenLunaLibNeverAddsItsRenderer() throws Throwable {
        campaignReadyToCapture();
        lunaLibHyperspace();
        SuiteSteps.Baseline baseline = new SuiteSteps.Baseline();

        StepOutcome captured = new SuiteSteps.CaptureBaselineStep(baseline)
                .advance(HarnessStepsTest.context(new HarnessLog(), 600, SuiteSteps.LUNA_RENDERER_WAIT_SECONDS));

        assertTrue(captured.passed(), captured.detail());
        assertTrue(captured.detail().endsWith(", without the LunaLib campaign renderer in hyperspace after 10 s"), captured.detail());
    }

    @Test
    void restoringTheBaselinePausesTheCampaignAgainWhenItWasPausedAtCapture() throws Throwable {
        AtomicBoolean campaignPaused = new AtomicBoolean(true);
        when(game.sector().isPaused()).thenAnswer(call -> campaignPaused.get());
        doAnswer(call -> {
            campaignPaused.set(call.getArgument(0));
            return null;
        }).when(game.sector()).setPaused(anyBoolean());
        campaignReadyToCapture();
        HarnessBaseline baseline = HarnessBaseline.capture(game.sector());
        campaignPaused.set(false);

        baseline.restore(game.sector());

        assertTrue(campaignPaused.get());
        assertTrue(baseline.describe().contains("the campaign paused"), baseline.describe());
    }
}
