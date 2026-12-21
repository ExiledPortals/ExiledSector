package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.mission.FleetSide;
import exiledsector.CurrentDialog;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.run.cleanup.ChartRunCloser;
import exiledsector.compat.FirstFailureLog;

import java.util.List;

final class SuiteSteps {

    static final float TEARDOWN_TIMEOUT_SECONDS = 60f;
    static final float LEAK_SETTLE_SECONDS = 5f;
    static final String LUNALIB_MOD_ID = "lunalib";
    static final String LUNA_RENDERER_ENTITY_TYPE = "luna_campaign_renderer";
    static final float LUNA_RENDERER_WAIT_SECONDS = 10f;

    static final class Baseline {
        private HarnessBaseline captured;

        HarnessBaseline captured() {
            return captured;
        }
    }

    private SuiteSteps() {
    }

    static final class CaptureBaselineStep implements HarnessStep {

        private final Baseline baseline;

        CaptureBaselineStep(Baseline baseline) {
            this.baseline = baseline;
        }

        @Override
        public String name() {
            return "captureBaseline";
        }

        @Override
        public StepOutcome advance(StepContext context) throws Throwable {
            if (Global.getCurrentState() == GameState.TITLE) {
                return StepOutcome.running("waiting for the save to finish loading");
            }
            StepOutcome notInCampaign = HarnessCampaign.notInCampaign(name());
            if (notInCampaign != null) {
                return notInCampaign;
            }
            SectorAPI sector = Global.getSector();
            boolean lunaRendererMissing = lunaRendererMissingFromHyperspace(sector);
            if (lunaRendererMissing && context.seconds() < LUNA_RENDERER_WAIT_SECONDS) {
                return StepOutcome.running("waiting for LunaLib to add its campaign renderer to hyperspace");
            }
            baseline.captured = HarnessBaseline.capture(sector);
            return StepOutcome.passed("baseline " + baseline.captured.describe()
                    + (lunaRendererMissing ? ", without the LunaLib campaign renderer in hyperspace after " + Math.round(LUNA_RENDERER_WAIT_SECONDS) + " s" : ""));
        }

        static boolean lunaRendererMissingFromHyperspace(SectorAPI sector) {
            LocationAPI hyperspace = sector.getHyperspace();
            if (hyperspace == null || !Global.getSettings().getModManager().isModEnabled(LUNALIB_MOD_ID)) {
                return false;
            }
            for (CustomCampaignEntityAPI entity : hyperspace.getCustomEntities()) {
                if (LUNA_RENDERER_ENTITY_TYPE.equals(entity.getCustomEntityType())) {
                    return false;
                }
            }
            return true;
        }
    }

    static final class StartCaseStep implements HarnessStep {

        private final SuiteCase suiteCase;

        StartCaseStep(SuiteCase suiteCase) {
            this.suiteCase = suiteCase;
        }

        SuiteCase suiteCase() {
            return suiteCase;
        }

        @Override
        public String name() {
            return "case " + suiteCase.id();
        }

        @Override
        public StepOutcome advance(StepContext context) {
            context.results().startCase(suiteCase.id());
            return StepOutcome.passed("seed " + suiteCase.seed() + (suiteCase.tags().isEmpty() ? "" : ", tags " + suiteCase.tags()));
        }
    }

    static final class TeardownStep implements HarnessStep {

        private final SuiteCase suiteCase;
        private final Baseline baseline;
        private float restoredAtSeconds = -1f;

        TeardownStep(SuiteCase suiteCase, Baseline baseline) {
            this.suiteCase = suiteCase;
            this.baseline = baseline;
        }

        @Override
        public String name() {
            return "teardown " + suiteCase.id();
        }

        @Override
        public StepOutcome advance(StepContext context) throws Throwable {
            HarnessBaseline captured = baseline.captured();
            if (captured == null) {
                return finish(context, StepOutcome.failed("no baseline was captured before the case"));
            }
            if (Global.getCurrentState() == GameState.COMBAT) {
                endCombat();
                return StepOutcome.running("ending combat");
            }
            SectorAPI sector = Global.getSector();
            if (finishBattleAndCloseDialog(sector)) {
                return StepOutcome.running("closing the interaction dialog");
            }
            if (restoredAtSeconds < 0f) {
                closeRun(sector);
                captured.restore(sector);
                FirstFailureLog.forgetAll();
                restoredAtSeconds = context.seconds();
                return StepOutcome.running("restored the baseline");
            }
            ChartRun stillOpen = ChartRuns.live();
            List<String> leaks = captured.leaks(sector);
            if (stillOpen == null && leaks.isEmpty()) {
                return finish(context, StepOutcome.passed("restored the baseline with nothing left behind"));
            }
            if (context.seconds() - restoredAtSeconds < LEAK_SETTLE_SECONDS) {
                return StepOutcome.running("waiting for the run to close");
            }
            List<String> arrivals = leaks.isEmpty() ? List.of() : captured.arrivals(sector);
            return finish(context, StepOutcome.failed((stillOpen == null ? "" : "run " + stillOpen.runId() + " is still open; ")
                    + (leaks.isEmpty() ? "" : "left behind " + leaks) + (arrivals.isEmpty() ? "" : "; new since the baseline " + arrivals)));
        }

        static boolean finishBattleAndCloseDialog(SectorAPI sector) {
            SpeedStep.restoreStepsPerFrame();
            HarnessBattle.finishOpen();
            InteractionDialogAPI dialog = CurrentDialog.orNull(sector);
            if (dialog == null) {
                return false;
            }
            dialog.dismiss();
            return true;
        }

        private static void endCombat() throws Throwable {
            CombatEngineAPI simulation = SimulatorAccess.simulation();
            if (simulation != null) {
                SpeedStep.resetSpeed(simulation);
                SimulatorAccess.leaveCombat(simulation);
                return;
            }
            CombatEngineAPI engine = Global.getCombatEngine();
            if (engine != null && !engine.isCombatOver()) {
                SpeedStep.resetSpeed(engine);
                engine.endCombat(0f, FleetSide.PLAYER);
            }
        }

        private static void closeRun(SectorAPI sector) {
            ChartRun run = ChartRuns.live();
            if (run != null) {
                ChartRunCloser.close(sector, run);
            }
        }

        private StepOutcome finish(StepContext context, StepOutcome outcome) {
            context.results().endCase();
            return outcome;
        }

        @Override
        public float timeoutSeconds() {
            return TEARDOWN_TIMEOUT_SECONDS;
        }
    }
}
