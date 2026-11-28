package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;

final class CloseDialogStep extends CampaignStep {

    @Override
    public String name() {
        return "closeDialog";
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        InteractionDialogAPI dialog = Global.getSector().getCampaignUI().getCurrentInteractionDialog();
        if (context.firstFrame()) {
            if (dialog == null) {
                return StepOutcome.failed("no interaction dialog is open");
            }
            dialog.dismiss();
            return StepOutcome.RUNNING;
        }
        return dialog == null ? StepOutcome.passed("closed the interaction dialog")
                : StepOutcome.running("the interaction dialog never closed");
    }
}
