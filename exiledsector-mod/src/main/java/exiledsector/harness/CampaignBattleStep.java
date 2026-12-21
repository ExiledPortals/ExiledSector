package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.json.JSONObject;

import java.util.Locale;

final class CampaignBattleStep implements HarnessStep {

    static final float DEFAULT_START_SECONDS = 60f;
    static final int DEPLOY_DIALOG_WAIT_FRAMES = 30;

    enum PipelineSide {
        ALLY("ally"),
        ENEMY("enemy");

        private final String scenarioName;

        PipelineSide(String scenarioName) {
            this.scenarioName = scenarioName;
        }

        String scenarioName() {
            return scenarioName;
        }

        static PipelineSide named(String name) {
            for (PipelineSide side : values()) {
                if (side.scenarioName.equals(name.toLowerCase(Locale.ROOT))) {
                    return side;
                }
            }
            throw new IllegalArgumentException("campaignBattle pipeline must be ally or enemy, not \"" + name + "\"");
        }
    }

    record Options(PipelineSide pipelineSide, long mapSeed, boolean forceObjectives, boolean aiRetreatAllowed, float startSeconds) {

        Options {
            if (mapSeed == 0L) {
                throw new IllegalArgumentException("campaignBattle needs a mapSeed other than 0, which the game treats as no seed");
            }
            if (startSeconds <= 0f) {
                throw new IllegalArgumentException("campaignBattle needs seconds above 0, not " + startSeconds);
            }
        }

        static Options parse(JSONObject step, long defaultSeed) {
            return new Options(PipelineSide.named(step.optString("pipeline", PipelineSide.ALLY.scenarioName())), step.optLong("mapSeed", defaultSeed),
                    step.optBoolean("forceObjectives", false), step.optBoolean("aiRetreat", true), (float) step.optDouble("seconds", DEFAULT_START_SECONDS));
        }
    }

    private final Options options;
    private HarnessBattle harnessBattle;
    private int combatFrames;
    private boolean deployDialogHandled;
    private boolean deployDialogDismissed;

    CampaignBattleStep(Options options) {
        this.options = options;
    }

    @Override
    public String name() {
        return "campaignBattle with the pipeline fleet as the " + options.pipelineSide().scenarioName() + " against its vanilla twin on map seed " + options.mapSeed()
                + (options.forceObjectives() ? " with objectives forced" : "") + (options.aiRetreatAllowed() ? "" : " without AI retreats");
    }

    @Override
    public float timeoutSeconds() {
        return options.startSeconds();
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        if (Global.getCurrentState() == GameState.COMBAT) {
            return advanceInCombat(Global.getCombatEngine());
        }
        StepOutcome notInCampaign = HarnessCampaign.notInCampaign(name());
        if (notInCampaign != null) {
            return notInCampaign;
        }
        if (harnessBattle == null) {
            return begin();
        }
        if (!harnessBattle.battleStarted()) {
            return harnessBattle.startWhenDialogReady() ? StepOutcome.running("waiting for the battle to load")
                    : StepOutcome.running("the battle dialog never opened");
        }
        return StepOutcome.running("waiting for the battle to load");
    }

    private StepOutcome begin() {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        CampaignFleetAPI pipelineFleet = HarnessNpcFleet.last(HarnessNpcFleet.Kind.PIPELINE);
        CampaignFleetAPI vanillaFleet = HarnessNpcFleet.last(HarnessNpcFleet.Kind.VANILLA);
        String missing = missingFleet(playerFleet, pipelineFleet, HarnessNpcFleet.Kind.PIPELINE);
        missing = missing != null ? missing : missingFleet(playerFleet, vanillaFleet, HarnessNpcFleet.Kind.VANILLA);
        if (missing != null) {
            return StepOutcome.failed(missing);
        }
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        if (campaignUI.getCurrentInteractionDialog() != null) {
            return StepOutcome.failed("an interaction dialog is already open; run closeDialog first");
        }
        boolean pipelineAllied = options.pipelineSide() == PipelineSide.ALLY;
        harnessBattle = HarnessBattle.begin(playerFleet, pipelineAllied ? pipelineFleet : vanillaFleet, pipelineAllied ? vanillaFleet : pipelineFleet, options);
        if (!harnessBattle.openDialog(campaignUI, playerFleet)) {
            harnessBattle.finish();
            return StepOutcome.failed("the campaign refused to open the battle dialog");
        }
        return StepOutcome.running("waiting for the battle dialog to open");
    }

    static String missingFleet(CampaignFleetAPI playerFleet, CampaignFleetAPI npcFleet, HarnessNpcFleet.Kind kind) {
        if (npcFleet == null) {
            return "no " + kind.madeBy() + " step ran before campaignBattle";
        }
        if (npcFleet.getContainingLocation() == null || npcFleet.getContainingLocation() != playerFleet.getContainingLocation()) {
            return "the last " + kind.madeBy() + " fleet isn't beside the player fleet any more; build it again in this case";
        }
        if (npcFleet.getBattle() != null) {
            return "the last " + kind.madeBy() + " fleet is already in a battle";
        }
        return npcFleet.getFleetData().getNumMembers() == 0 ? "the last " + kind.madeBy() + " fleet has no ships" : null;
    }

    private StepOutcome advanceInCombat(CombatEngineAPI engine) throws Throwable {
        if (harnessBattle == null || engine.isSimulation()) {
            return StepOutcome.failed("campaignBattle starts a battle from the campaign, not from inside another combat");
        }
        combatFrames++;
        if (!deployDialogHandled) {
            deployDialogDismissed = SimulatorAccess.closeDeployDialog();
            deployDialogHandled = deployDialogDismissed || combatFrames > DEPLOY_DIALOG_WAIT_FRAMES;
            return StepOutcome.running("waiting for the deployment dialog");
        }
        if (SimulatorAccess.showingDialog(engine)) {
            deployDialogDismissed |= SimulatorAccess.closeDeployDialog();
            return StepOutcome.running("a dialog stayed open over the battle");
        }
        if (SimulatorAccess.showingMap(engine) || engine.isPaused()) {
            SimulatorAccess.closeMapAndUnpause(engine);
            return StepOutcome.running("the battle stayed paused or on the map");
        }
        harnessBattle.sidelineDeployedPlayerShip(engine);
        return StepOutcome.passed("battle running with " + (deployDialogDismissed ? "the deployment dialog dismissed" : "no deployment dialog shown")
                + ", " + harnessBattle.describePlayerShip() + ", " + engine.getObjectives().size() + " objectives on the map");
    }
}
