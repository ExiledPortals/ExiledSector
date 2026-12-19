package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.UseVerdict;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.HullItemSocketLimits;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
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
        ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
        SkillNode socket = emptyAllocatedSocket(shipData, item);
        if (socket == null) {
            return StepOutcome.failed(member.getShipName() + " has no empty allocated socket for " + definitionId);
        }
        UseVerdict refusal = HullItemSocketLimits.refusal(item, socket.getId(), shipData.getSocketedItems());
        if (!refusal.allowed() || !shipData.socketItem(socket.getId(), item.id())) {
            return StepOutcome.failed(definitionId + " could not be socketed into " + socket.getId() + ": " + refusal.refusalKey());
        }
        ShipEditSession.applyChange(member, null, Global.getSector().getPlayerFleet().getCargo());
        return StepOutcome.passed("socketed " + definitionId + " into " + socket.getId() + " on " + member.getShipName());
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
