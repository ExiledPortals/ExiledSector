package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.ModuleLinks;
import exiledsector.items.HullItemSocketLimits;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UseVerdict;
import exiledsector.items.hull.SectionItem;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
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
        if (!(item instanceof SectionItem hullItem) || hullItem.section() == null) {
            return StepOutcome.failed(definitionId + " is not a hull item");
        }
        String recordId = member.getId();
        if (moduleSlotId != null) {
            recordId = moduleRecordId(member);
            if (recordId == null) {
                return StepOutcome.failed(member.getShipName() + " has no module in slot " + moduleSlotId + " with its own skill tree");
            }
        }
        ShipSkillData shipData = ShipSkillDataManager.get(recordId);
        SkillNode socket = emptyAllocatedSocket(shipData, item);
        if (socket == null) {
            return StepOutcome.failed(member.getShipName() + " has no empty allocated socket for " + definitionId
                    + (moduleSlotId == null ? "" : " in module " + moduleSlotId));
        }
        UseVerdict refusal = HullItemSocketLimits.refusal(item, socket.getId(), shipData.getSocketedItems());
        if (!refusal.allowed() || !shipData.socketItem(socket.getId(), item.id())) {
            return StepOutcome.failed(definitionId + " could not be socketed into " + socket.getId() + ": " + refusal.refusalKey());
        }
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed("socketed " + definitionId + " into " + socket.getId() + " on " + member.getShipName()
                + (moduleSlotId == null ? "" : "'s module " + moduleSlotId + " (record " + recordId + ")"));
    }

    private String moduleRecordId(FleetMemberAPI parentMember) {
        ShipVariantAPI parentVariant = parentMember.getVariant();
        ModuleLinks.sync(parentMember, null);
        ShipVariantAPI moduleVariant = parentVariant == null ? null : parentVariant.getModuleVariant(moduleSlotId);
        return moduleVariant == null ? null : ShipRecords.taggedShipId(moduleVariant);
    }

    private static SkillNode emptyAllocatedSocket(ShipSkillData shipData, Item item) {
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && shipData.getSocketedItem(nodeId) == null && NodeSocketable.fits(item, node)) {
                return node;
            }
        }
        return null;
    }
}
