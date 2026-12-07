package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.HullUpgradeRules;
import exiledsector.items.hull.ShipSection;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.ui.refit.ShipEditSession;

final class InstallHullItemStep extends CampaignStep {

    private final String shipSelector;
    private final String definitionId;
    private final long seed;

    InstallHullItemStep(String shipSelector, String definitionId, long seed) {
        if (definitionId.isBlank()) {
            throw new IllegalArgumentException("installHullItem needs an item definition id");
        }
        this.shipSelector = shipSelector;
        this.definitionId = definitionId;
        this.seed = seed;
    }

    @Override
    public String name() {
        return "installHullItem " + definitionId + " on " + shipSelector;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        FleetMemberAPI member = OpenSkillTreeStep.member(Global.getSector().getPlayerFleet(), shipSelector);
        if (member == null) {
            return StepOutcome.failed("no fleet member matches \"" + shipSelector + "\"; use flagship, a fleet index, a hull id or a ship name");
        }
        ItemDefinition definition = ItemDefinitions.get(definitionId);
        if (definition == null) {
            return StepOutcome.failed("no item definition \"" + definitionId + "\"");
        }
        Item item = ItemStore.get().add(definition, seed);
        if (!(item instanceof HullItem hullItem) || hullItem.section() == null) {
            return StepOutcome.failed(definitionId + " is not a hull item");
        }
        ShipSection section = hullItem.section();
        ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
        boolean unlockedFree = !shipData.isSectionUnlocked(section.id()) && shipData.unlockSection(section.id());
        if (!HullUpgradeRules.socket(shipData, section, item, ShipProfile.of(member), ShipSkillDataManager.all())) {
            return StepOutcome.failed(definitionId + " could not be socketed into " + section.id() + ": "
                    + HullUpgradeRules.socketBlock(shipData, section, item, ShipProfile.of(member)));
        }
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed("installed " + definitionId + " in the " + section.id() + " section of " + member.getShipName()
                + (unlockedFree ? ", unlocking the section for free" : ""));
    }
}
