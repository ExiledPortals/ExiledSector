package exiledsector.harness;

import com.fs.starfarer.api.Global;

final class SaveGameStep extends CampaignStep {

    @Override
    public String name() {
        return "saveGame";
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        if (!Global.getSector().getCampaignUI().cmdSave()) {
            return StepOutcome.failed("the campaign refused to save; the game log has its message");
        }
        return StepOutcome.passed("saved " + Global.getSector().getPlayerPerson().getNameString() + "'s game");
    }
}
