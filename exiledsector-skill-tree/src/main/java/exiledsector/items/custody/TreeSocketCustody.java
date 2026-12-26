package exiledsector.items.custody;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.anchor.SocketedAnchorRelease;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.persistence.SkillTreeTemplateStore;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.UnsocketedItems;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.template.SkillTreeTemplate;
import exiledsector.ui.node.SocketSettling;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
        Map<String, String> itemIdsBySocket = Map.copyOf(shipData.getSocketedItems());
        if (!destroyed) {
            return ShipTrees.unsocket(shipData, itemIdsBySocket.keySet()).releasedNodes().charges();
        }
        itemIdsBySocket.forEach((nodeId, itemId) -> {
            shipData.unsocketItem(nodeId);
            NodeGrantStatus.forget(itemId);
            Item item = store.find(itemId);
            if (item != null) {
                store.remove(item);
            }
        });
        return List.of();
    }

    @Override
    public boolean unsocketIfMisfit(ShipSkillData shipData, Item item) {
        for (Map.Entry<String, String> socketEntry : List.copyOf(shipData.getSocketedItems().entrySet())) {
            String nodeId = socketEntry.getKey();
            if (socketEntry.getValue().equals(item.id())
                    && (!fitsTreeSocket(item, nodeId) || SocketLimits.limitReached(item, nodeId, shipData.getSocketedItems()))) {
                ShipTrees.unsocket(shipData, List.of(nodeId)).refundToPlayer();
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
                UnsocketedItems unsocketed = ShipTrees.unsocket(shipData, List.of(nodeId));
                unsocketed.refundToPlayer();
                unsocketed.itemIds().stream().map(store::find).filter(Objects::nonNull).forEach(returnedItems::add);
            }
        }
        return returnedItems;
    }

    @Override
    public void itemChanged(Item item) {
        if (!SkillTreeSetting.enabled()) {
            return;
        }
        for (Map.Entry<String, ShipSkillData> shipEntry : ShipSkillDataManager.all().entrySet()) {
            if (shipEntry.getValue().getSocketedItems().containsValue(item.id())) {
                FleetMemberAPI hostMember = SocketCustody.ownedShips().get(shipEntry.getKey());
                if (hostMember != null && hostMember.getId().equals(shipEntry.getKey())) {
                    SocketSettling.settle(hostMember);
                }
                return;
            }
        }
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
