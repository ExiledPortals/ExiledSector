package exiledsector.ui.node;

import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

final class ReleaseConfirmation {

    static final float ARM_SECONDS = 4f;
    static final String DEALLOCATE_ACTION = "deallocate:";
    static final String INSTALL_ACTION = "install:";
    static final String EMPTY_ACTION = "empty:";

    private String armedActionKey;
    private String armedNodeId;
    private String armedWarning;
    private float remainingSeconds;

    static String releaseWarning(NodeAllocator allocator, SkillNode node, Consumer<ShipSkillData> change, IntSupplier opCostPerNode) {
        ShipSkillData skillData = allocator.data();
        Set<String> releasedWithNode = allocator.previewRelease(change);
        Set<String> released = new LinkedHashSet<>(releasedWithNode);
        released.remove(node.getId());
        String partnerId = ShipTreeLinks.anchorPartner(skillData, node.getId());
        if (partnerId != null) {
            released.remove(partnerId);
        }
        List<String> grantedNodeIds = ShipTreeLinks.grantedNodesBySocket(skillData).getOrDefault(node.getId(), List.of());
        grantedNodeIds.stream().filter(skillData::isGrantFree).forEach(released::remove);
        if (released.isEmpty()) {
            return null;
        }
        Set<String> releasedOnRequest = new LinkedHashSet<>(releasedWithNode);
        releasedOnRequest.removeAll(released);
        int returnedOpNodes = ShipTrees.opNodesReturnedBy(skillData, releasedWithNode) - ShipTrees.opNodesReturnedBy(skillData, releasedOnRequest);
        int returnedOp = returnedOpNodes * opCostPerNode.getAsInt();
        String warningKey;
        if (holdsRadiusSubroutine(skillData, node)) {
            warningKey = "socketable.doctrine.releaseConfirm";
        } else {
            warningKey = partnerId == null && !grantedNodeIds.isEmpty() ? "subroutine.grant.releaseConfirm" : "socketable.anchor.closeConfirm";
        }
        return Translation.msg(warningKey).count(released.size()).arg("op", returnedOp).text();
    }

    static boolean holdsRadiusSubroutine(ShipSkillData skillData, SkillNode node) {
        Item socketed = ItemStore.lookup(skillData.getSocketedItem(node.getId()));
        return socketed instanceof DoctrineArchive || SubroutineRadius.hasRadius(socketed);
    }

    boolean confirm(String actionKey) {
        if (actionKey.equals(armedActionKey)) {
            disarm();
            return true;
        }
        return false;
    }

    void arm(String actionKey, String nodeId, String warning) {
        armedActionKey = actionKey;
        armedNodeId = nodeId;
        armedWarning = warning;
        remainingSeconds = ARM_SECONDS;
    }

    void advance(float amount) {
        if (armedActionKey == null) {
            return;
        }
        remainingSeconds -= amount;
        if (remainingSeconds <= 0f) {
            disarm();
        }
    }

    String warningFor(String nodeId) {
        return nodeId != null && nodeId.equals(armedNodeId) ? armedWarning : null;
    }

    String warningForAction(String actionKey) {
        return actionKey != null && actionKey.equals(armedActionKey) ? armedWarning : null;
    }

    void disarm() {
        armedActionKey = null;
        armedNodeId = null;
        armedWarning = null;
        remainingSeconds = 0f;
    }
}
