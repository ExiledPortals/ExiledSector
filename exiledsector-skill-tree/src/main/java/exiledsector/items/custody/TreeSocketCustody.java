package exiledsector.items.custody;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.anchor.SocketedAnchorRelease;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.TreeReach;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.template.SkillTreeTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TreeSocketCustody implements ShipCustody {

    public static final TreeSocketCustody INSTANCE = new TreeSocketCustody();

    private TreeSocketCustody() {
    }

    @Override
    public boolean holdsItems(ShipSkillData shipData) {
        return !shipData.getSocketedItems().isEmpty();
    }

    @Override
    public List<SkillItemCost> release(ShipSkillData shipData, boolean destroyed, ItemStore store) {
        Set<String> grantOnlyBefore = destroyed ? Set.of() : grantOnlyNodeIds(shipData);
        for (String nodeId : Set.copyOf(shipData.getSocketedItems().keySet())) {
            String itemId = shipData.unsocketItem(nodeId);
            NodeGrantStatus.forget(itemId);
            Item item = store.find(itemId);
            if (destroyed && item != null) {
                store.remove(item);
            }
        }
        if (destroyed) {
            return List.of();
        }
        return ShipTrees.releaseUngrantedFreeNodes(shipData, SkillTree.topology(), StartingRoots.resolveId(shipData), grantOnlyBefore).charges();
    }

    private static Set<String> grantOnlyNodeIds(ShipSkillData shipData) {
        if (ShipTreeLinks.grantedNodesBySocket(shipData).isEmpty()) {
            return Set.of();
        }
        return TreeReach.grantOnlyNodeIds(shipData, SkillTree.topology(), StartingRoots.resolveId(shipData));
    }

    @Override
    public boolean unsocketIfMisfit(ShipSkillData shipData, Item item) {
        for (Map.Entry<String, String> socketEntry : List.copyOf(shipData.getSocketedItems().entrySet())) {
            String nodeId = socketEntry.getKey();
            if (socketEntry.getValue().equals(item.id())
                    && (!fitsTreeSocket(item, nodeId) || SocketLimits.limitReached(item, nodeId, shipData.getSocketedItems()))) {
                shipData.unsocketItem(nodeId);
                return true;
            }
        }
        return false;
    }

    @Override
    public List<Item> returnMisfits(ShipSkillData shipData, ItemStore store) {
        List<Item> returnedItems = new ArrayList<>();
        for (Map.Entry<String, String> socketEntry : List.copyOf(shipData.getSocketedItems().entrySet())) {
            Item socketedItem = store.find(socketEntry.getValue());
            String nodeId = socketEntry.getKey();
            if (socketedItem != null && SocketedAnchorRelease.returnsAsMisfit(socketedItem) && !fitsTreeSocket(socketedItem, nodeId)) {
                shipData.unsocketItem(nodeId);
                returnedItems.add(socketedItem);
            }
        }
        return returnedItems;
    }

    @Override
    public void enforceLimits(Map<String, ShipSkillData> shipDataById, ItemStore store) {
        SocketLimits.unsocketExtras(shipDataById, store);
    }

    public static boolean fitsTreeSocket(Item item) {
        return item instanceof NodeSocketable;
    }

    private static boolean fitsTreeSocket(Item item, String nodeId) {
        SkillNode node = SkillTree.get(nodeId);
        return fitsTreeSocket(item) && (node == null || item.heldBy(node.getType().getTier()));
    }

    @Override
    public void forgetShip(String shipId) {
        SkillTreeTemplateStore.clearAssignment(shipId);
    }

    @Override
    public void moveShip(String fromShipId, String toShipId) {
        SkillTreeTemplate assignedTemplate = SkillTreeTemplateStore.assignedTo(fromShipId);
        SkillTreeTemplateStore.clearAssignment(fromShipId);
        if (assignedTemplate != null) {
            SkillTreeTemplateStore.assign(toShipId, assignedTemplate.id());
        }
    }
}
