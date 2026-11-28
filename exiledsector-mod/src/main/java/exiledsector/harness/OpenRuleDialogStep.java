package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.impl.campaign.RuleBasedInteractionDialogPluginImpl;

final class OpenRuleDialogStep extends CampaignStep {

    private final String trigger;

    OpenRuleDialogStep(String trigger) {
        if (trigger == null || trigger.isBlank()) {
            throw new IllegalArgumentException("openRuleDialog needs a rules.csv trigger, such as \"SierraConvOpen\"");
        }
        this.trigger = trigger.trim();
    }

    @Override
    public String name() {
        return "openRuleDialog " + trigger;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        if (context.firstFrame()) {
            CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
            if (campaignUI.getCurrentInteractionDialog() != null) {
                return StepOutcome.failed("an interaction dialog is already open; run closeDialog first");
            }
            if (!campaignUI.showInteractionDialog(new RuleBasedInteractionDialogPluginImpl(trigger), playerFleet)) {
                return StepOutcome.failed("the campaign refused to open a dialog for " + trigger);
            }
            return StepOutcome.RUNNING;
        }
        if (campaignUI.getCurrentInteractionDialog() != null) {
            return StepOutcome.passed("opened the rule dialog " + trigger);
        }
        return StepOutcome.running("the rule dialog " + trigger + " never opened");
    }
}
