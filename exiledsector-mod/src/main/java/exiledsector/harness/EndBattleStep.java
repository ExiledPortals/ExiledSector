package exiledsector.harness;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.mission.FleetSide;
import exiledsector.CurrentDialog;

final class EndBattleStep implements HarnessStep {

    static final float END_DELAY_SECONDS = 0f;
    static final int DIALOG_GRACE_FRAMES = 30;

    private boolean endRequested;
    private HarnessBattle endingBattle;
    private int campaignFrames;

    @Override
    public String name() {
        return "endBattle";
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        GameState state = Global.getCurrentState();
        if (state == GameState.COMBAT) {
            return endCombat(Global.getCombatEngine());
        }
        if (state != GameState.CAMPAIGN) {
            return StepOutcome.running("waiting for the campaign");
        }
        HarnessBattle stillOpen = HarnessBattle.open();
        InteractionDialogAPI dialog = CurrentDialog.orNull(Global.getSector());
        if (stillOpen == null && dialog == null) {
            return StepOutcome.passed(endedDetail() + restoredPause());
        }
        campaignFrames++;
        if (campaignFrames < DIALOG_GRACE_FRAMES) {
            return StepOutcome.running("waiting for the battle dialog to finish the battle");
        }
        HarnessBattle.finishOpen();
        if (dialog != null) {
            dialog.dismiss();
        }
        return StepOutcome.failed((stillOpen == null ? "the battle was finished but its dialog stayed open"
                : "the battle dialog never finished the battle") + "; the harness finished the battle and closed the dialog");
    }

    private String endedDetail() {
        if (!endRequested) {
            return "no campaign battle was left to end";
        }
        return endingBattle != null && endingBattle.finishedByDialog() ? "the battle dialog finished the battle and closed" : "the combat ended with no campaign battle open";
    }

    private String restoredPause() {
        if (endingBattle == null) {
            return "";
        }
        boolean campaignPaused = endingBattle.campaignPausedBefore();
        Global.getSector().setPaused(campaignPaused);
        return campaignPaused ? ", with the campaign paused as before the battle" : ", with the campaign running as before the battle";
    }

    private StepOutcome endCombat(CombatEngineAPI engine) {
        if (engine.isSimulation()) {
            return StepOutcome.failed("endBattle ends a campaign battle; use endSimulation in the simulator");
        }
        if (!endRequested) {
            endRequested = true;
            endingBattle = HarnessBattle.open();
            SpeedStep.resetSpeed(engine);
            engine.endCombat(END_DELAY_SECONDS, FleetSide.PLAYER);
        }
        return StepOutcome.running("waiting for the battle to end");
    }
}
