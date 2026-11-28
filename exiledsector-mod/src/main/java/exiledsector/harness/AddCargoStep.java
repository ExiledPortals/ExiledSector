package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;

final class AddCargoStep extends CampaignStep {

    private final String commodityId;
    private final int amount;

    AddCargoStep(String commodityId, int amount) {
        HarnessScenario.requirePositive("addCargo needs an amount", amount);
        this.commodityId = commodityId;
        this.amount = amount;
    }

    @Override
    public String name() {
        return "addCargo " + amount + " " + commodityId;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        if (!commodityExists(commodityId)) {
            return StepOutcome.failed("no commodity \"" + commodityId + "\"");
        }
        CargoAPI cargo = Global.getSector().getPlayerFleet().getCargo();
        cargo.addCommodity(commodityId, amount);
        return StepOutcome.passed("the player fleet now carries " + Math.round(cargo.getCommodityQuantity(commodityId)) + " " + commodityId);
    }

    private static boolean commodityExists(String commodityId) {
        for (CommoditySpecAPI spec : Global.getSettings().getAllCommoditySpecs()) {
            if (spec.getId().equals(commodityId)) {
                return true;
            }
        }
        return false;
    }
}
