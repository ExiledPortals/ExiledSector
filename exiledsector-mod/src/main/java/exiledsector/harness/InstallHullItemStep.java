package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import exiledsector.effects.ModuleLinks;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.HullUpgradeRules;
import exiledsector.items.hull.ModuleHullItems;
import exiledsector.items.hull.ShipSection;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.ui.refit.ShipEditSession;

final class InstallHullItemStep extends CampaignStep {

    private final String shipSelector;
    private final String definitionId;
    private final long seed;
    private final String moduleSlotId;

    InstallHullItemStep(String shipSelector, String definitionId, long seed, String moduleSlotId) {
        if (definitionId.isBlank()) {
            throw new IllegalArgumentException("installHullItem needs an item definition id");
        }
        this.shipSelector = shipSelector;
        this.definitionId = definitionId;
        this.seed = seed;
        this.moduleSlotId = moduleSlotId == null || moduleSlotId.isBlank() ? null : moduleSlotId;
    }

    @Override
    public String name() {
        return "installHullItem " + definitionId + " on " + shipSelector + (moduleSlotId == null ? "" : " module " + moduleSlotId);
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) {
        FleetMemberAPI member = ShipSelector.member(Global.getSector().getPlayerFleet(), shipSelector);
        if (member == null) {
            return ShipSelector.noMatch(shipSelector);
        }
        ItemDefinition definition = ItemDefinitions.get(definitionId);
        if (definition == null) {
            return StepOutcome.failed("no item definition \"" + definitionId + "\"");
        }
        Item item = ItemStore.get().add(definition, seed);
        if (!(item instanceof HullItem hullItem) || hullItem.section() == null) {
            return StepOutcome.failed(definitionId + " is not a hull item");
        }
        FleetMemberAPI socketedMember = member;
        if (moduleSlotId != null) {
            socketedMember = moduleMember(member);
            if (socketedMember == null) {
                return StepOutcome.failed(member.getShipName() + " has no module in slot " + moduleSlotId
                        + " that holds its own hull items; is the module hull items setting on?");
            }
        }
        ShipSection section = hullItem.section();
        ShipSkillData shipData = ShipSkillDataManager.get(socketedMember.getId());
        boolean unlockedFree = !shipData.isSectionUnlocked(section.id()) && shipData.unlockSection(section.id());
        ShipProfile profile = ShipProfile.of(socketedMember);
        if (!HullUpgradeRules.socket(shipData, section, item, profile, ShipSkillDataManager.all())) {
            return StepOutcome.failed(definitionId + " could not be socketed into " + section.id() + ": "
                    + HullUpgradeRules.socketBlock(shipData, section, item, profile));
        }
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed("installed " + definitionId + " in the " + section.id() + " section of " + member.getShipName()
                + (moduleSlotId == null ? "" : "'s module " + moduleSlotId + " (record " + socketedMember.getId() + ")")
                + (unlockedFree ? ", unlocking the section for free" : ""));
    }

    private FleetMemberAPI moduleMember(FleetMemberAPI parentMember) {
        ShipVariantAPI parentVariant = parentMember.getVariant();
        ModuleLinks.sync(parentMember, null);
        ShipVariantAPI moduleVariant = parentVariant == null ? null : parentVariant.getModuleVariant(moduleSlotId);
        String recordId = moduleVariant == null ? null : ModuleHullItems.ownRecordId(moduleVariant);
        if (recordId == null) {
            return null;
        }
        FleetMemberAPI moduleMember = Global.getFactory().createFleetMember(FleetMemberType.SHIP, moduleVariant);
        moduleMember.setId(recordId);
        return moduleMember;
    }
}
