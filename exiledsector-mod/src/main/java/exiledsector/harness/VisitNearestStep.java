package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;

final class VisitNearestStep extends CampaignStep {

    private final String target;
    private String visitedName;

    VisitNearestStep(String target) {
        if (!CampaignTargets.isKnown(target)) {
            throw new IllegalArgumentException("visitNearest needs a custom entity type, such as \"station_research\", or a target: "
                    + CampaignTargets.DESCRIPTION + ", not \"" + target + "\"");
        }
        this.target = target.trim();
    }

    static VisitNearestStep ofType(String entityType) {
        if (entityType == null || entityType.isBlank()) {
            throw new IllegalArgumentException("visitNearest needs a custom entity type, such as \"station_research\"");
        }
        return new VisitNearestStep(CampaignTargets.ENTITY_PREFIX + entityType.trim());
    }

    @Override
    public String name() {
        return "visitNearest " + target;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        if (context.firstFrame()) {
            if (campaignUI.getCurrentInteractionDialog() != null) {
                return StepOutcome.failed("an interaction dialog is already open; run closeDialog first");
            }
            SectorEntityToken nearest = CampaignTargets.entity(target);
            if (nearest == null) {
                return StepOutcome.failed(CampaignTargets.unknownTargetMessage(target));
            }
            visitedName = nearest.getName();
            if (!campaignUI.showInteractionDialog(nearest)) {
                return StepOutcome.failed("the campaign refused to open a dialog with " + visitedName);
            }
            return StepOutcome.RUNNING;
        }
        if (campaignUI.getCurrentInteractionDialog() != null) {
            return StepOutcome.passed("opened the interaction dialog with " + visitedName);
        }
        return StepOutcome.running("the interaction dialog with " + visitedName + " never opened");
    }
}
