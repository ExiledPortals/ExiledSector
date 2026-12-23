package exiledsector.harness;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.unlocked.UnlockedItem;

import java.util.List;

final class AddUnlockedLpcStep extends AddUnlockedItemStep {

    static final int NO_BAY = -1;

    private final int bayIndex;

    AddUnlockedLpcStep(String baseWingId, String rarityName, String uniqueId, List<String> modifierIds, long seed, String shipSelector, int bayIndex) {
        super("addUnlockedLpc", "fighter wing", "LPC", UnlockedLpcs.CATALOGUE, baseWingId, rarityName, uniqueId, modifierIds, seed, shipSelector);
        this.bayIndex = bayIndex;
    }

    @Override
    protected StepOutcome fit(FleetMemberAPI member, UnlockedItem added, String baseId, String addedText) {
        ShipVariantAPI variant = member.getVariant();
        int bayCount = variant.getHullSpec().getFighterBays();
        int chosenBay = bayIndex == NO_BAY ? 0 : bayIndex;
        if (chosenBay >= bayCount) {
            return StepOutcome.failed(addedText + ", but " + member.getShipName() + " has no fighter bay " + chosenBay);
        }
        if (variant.getHullSpec().isBuiltInWing(chosenBay)) {
            return StepOutcome.failed(addedText + ", but fighter bay " + chosenBay + " on " + member.getShipName() + " holds a built-in wing");
        }
        added.fitting().fit(variant, Integer.toString(chosenBay), added.specId());
        return StepOutcome.passed(addedText + " and fitted it in fighter bay " + chosenBay + " on " + member.getShipName());
    }
}
