package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import org.json.JSONObject;

final class VisitColonyStep extends CampaignStep {

    private String colonyName;

    @Override
    public String name() {
        return "visitColony";
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        if (context.firstFrame()) {
            if (campaignUI.getCurrentInteractionDialog() != null) {
                return StepOutcome.failed("an interaction dialog is already open; run closeDialog first");
            }
            JSONObject colony = context.results().data(FoundColonyStep.COLONY_DATA);
            String marketId = colony == null ? null : colony.optString(FoundColonyStep.MARKET_ID_KEY, null);
            MarketAPI market = marketId == null ? null : Global.getSector().getEconomy().getMarket(marketId);
            if (market == null || market.getPrimaryEntity() == null) {
                return StepOutcome.failed("visitColony needs a colony founded earlier in this run by foundColony");
            }
            colonyName = market.getName();
            if (!campaignUI.showInteractionDialog(market.getPrimaryEntity())) {
                return StepOutcome.failed("the campaign refused to open a dialog with " + colonyName);
            }
            return StepOutcome.RUNNING;
        }
        if (campaignUI.getCurrentInteractionDialog() != null) {
            return StepOutcome.passed("opened the interaction dialog with " + colonyName);
        }
        return StepOutcome.running("the interaction dialog with " + colonyName + " never opened");
    }
}
