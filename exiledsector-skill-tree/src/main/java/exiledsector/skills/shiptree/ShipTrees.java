package exiledsector.skills.shiptree;

import exiledsector.items.doctrine.DoctrineOverrides;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.skills.allocation.ReleasedNodes;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class ShipTrees {

    private ShipTrees() {
    }

    // TODO: remove once the NPC build tests call StartingRoots.resolveId
    public static String resolveStartingRootId(ShipSkillData data) {
        return StartingRoots.resolveId(data);
    }

    // TODO: remove once NpcLevelCapTest calls FreeAllocations.trimToLevel
    public static List<String> trimFreeAllocationsToLevel(ShipSkillData data, Map<String, SkillNode> tree, SkillTreeTopology topology) {
        return FreeAllocations.trimToLevel(data, tree, topology);
    }

    public static int usedNodeSlots(ShipSkillData data) {
        int used = 0;
        for (String nodeId : data.allocatedNodeIds) {
            if (takesNodeSlot(data, nodeId)) {
                used++;
            }
        }
        return used;
    }

    public static boolean takesNodeSlot(ShipSkillData data, String nodeId) {
        return !data.isGrantFree(nodeId) && !ShipTreeLinks.isFreeWormholePartner(data, nodeId);
    }

    public static void selectOption(ShipSkillData data, SkillNode node, SkillType chosenOption, int opCost) {
        data.revision++;
        if (!data.isAllocated(node.getId())) {
            ItemCostLedger.discard(data, node.getId());
            data.charge(node.getId(), opCost);
        }
        data.allocatedNodeIds.add(node.getId());
        if (data.choiceSelections == null) data.choiceSelections = new LinkedHashMap<>();
        data.choiceSelections.put(node.getId(), chosenOption.getId());
    }

    public static void allocateGranted(ShipSkillData data, SkillNode node) {
        boolean rewritten = DoctrineOverrides.replacementType(data, node) != null;
        data.revision++;
        String nodeId = node.getId();
        if (rewritten) {
            data.replacementAllocatedNodeIds().add(nodeId);
        }
        ItemCostLedger.discard(data, nodeId);
        data.dormantNodeIds().remove(nodeId);
        data.allocatedNodeIds.add(nodeId);
        data.subroutineGrantedNodeIds().add(nodeId);
    }

    public static void allocateFleetGrant(ShipSkillData data, SkillNode node) {
        allocateGranted(data, node);
        data.fleetGrantNodeIds().add(node.getId());
    }

    public static boolean isFleetGrantable(SkillNode node) {
        SkillTier tier = node.getType().getTier();
        return !tier.isWormhole() && tier != SkillTier.ROOT && !tier.holdsItem();
    }

    public static List<String> dropFleetGrants(ShipSkillData data) {
        if (data.fleetGrantNodeIds == null || data.fleetGrantNodeIds.isEmpty()) {
            return List.of();
        }
        data.fleetGrantNodeIds.clear();
        return releaseUnreachable(data, SkillTree.topology(), StartingRoots.resolveId(data)).nodeIds();
    }

    private static List<String> ungrantedFreeNodeIds(ShipSkillData data) {
        if (data.subroutineGrantedNodeIds == null || data.subroutineGrantedNodeIds.isEmpty()) {
            return List.of();
        }
        Set<String> granted = ShipTreeLinks.grantedNodeIds(data);
        if (data.fleetGrantNodeIds != null) {
            granted.addAll(data.fleetGrantNodeIds);
        }
        if (data.socketedItems != null && data.dormantNodeIds != null) {
            NodeGrants.GrantLookup lookup = NodeGrants.lookup();
            data.socketedItems.forEach((socketId, itemId) -> {
                if (data.dormantNodeIds.contains(socketId)) {
                    granted.addAll(lookup.grantedNodeIds(itemId));
                }
            });
        }
        List<String> ungranted = new ArrayList<>();
        for (String nodeId : data.subroutineGrantedNodeIds) {
            if (data.allocatedNodeIds.contains(nodeId) && !granted.contains(nodeId) && !AiSubsystemNodes.isAiSubsystemNodeId(nodeId)) {
                ungranted.add(nodeId);
            }
        }
        return ungranted;
    }

    public static ReleasedNodes releaseUngrantedFreeNodes(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId) {
        return releaseUngrantedFreeNodes(data, topology, satisfiedRootId, Set.of());
    }

    public static ReleasedNodes releaseUngrantedFreeNodes(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Set<String> alsoReleasable) {
        List<String> ungranted = ungrantedFreeNodeIds(data);
        if (ungranted.isEmpty() && alsoReleasable.isEmpty()) {
            return ReleasedNodes.NONE;
        }
        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
        reachableBefore.addAll(ungranted);
        reachableBefore.addAll(alsoReleasable);
        return releaseNewlyStranded(data, topology, satisfiedRootId, reachableBefore);
    }

    public static UnsocketedItems unsocket(ShipSkillData data, Collection<String> socketIds) {
        return unsocket(data, SkillTree.topology(), StartingRoots.resolveId(data), socketIds);
    }

    public static UnsocketedItems unsocket(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Collection<String> socketIds) {
        Map<String, String> itemIdsBySocketBefore = new TreeMap<>(data.getSocketedItems());
        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(data, topology, satisfiedRootId);
        socketIds.forEach(data::unsocketItem);
        reachableBefore.addAll(ungrantedFreeNodeIds(data));
        ReleasedNodes releasedNodes = releaseNewlyStranded(data, topology, satisfiedRootId, reachableBefore);
        List<String> unsocketedItemIds = new ArrayList<>();
        itemIdsBySocketBefore.forEach((socketId, itemId) -> {
            if (!itemId.equals(data.getSocketedItem(socketId))) {
                NodeGrantStatus.forget(itemId);
                unsocketedItemIds.add(itemId);
            }
        });
        return new UnsocketedItems(unsocketedItemIds, releasedNodes);
    }

    public static List<String> openAnchorWormholes(ShipSkillData data, int maxAllocatedNodes) {
        List<String> openedExitIds = new ArrayList<>();
        AnchorLinks.ExitLookup lookup = AnchorLinks.lookup();
        for (Map.Entry<String, String> link : List.copyOf(ShipTreeLinks.anchorExitsBySocket(data).entrySet())) {
            String exitId = link.getValue();
            if (!data.isAllocated(exitId) && usedNodeSlots(data) < maxAllocatedNodes && canOpen(data, link.getKey(), lookup)) {
                data.revision++;
                ItemCostLedger.discard(data, exitId);
                data.dormantNodeIds().remove(exitId);
                data.allocatedNodeIds.add(exitId);
                data.pairGrantedNodeIds().add(exitId);
                openedExitIds.add(exitId);
            }
        }
        return openedExitIds;
    }

    private static boolean canOpen(ShipSkillData data, String socketId, AnchorLinks.ExitLookup lookup) {
        String itemId = data.getSocketedItem(socketId);
        return itemId != null && lookup.canOpen(itemId);
    }

    public static int getSpentOp(ShipSkillData data, int opCostPerNode) {
        return paidNodeCount(data) * opCostPerNode;
    }

    public static int paidNodeCount(ShipSkillData data) {
        String startingRoot = StartingRoots.resolveId(data);
        int paid = 0;
        for (String nodeId : data.allocatedNodeIds) {
            if (!data.isFreeNode(nodeId) && !nodeId.equals(startingRoot)) {
                paid++;
            }
        }
        return paid;
    }

    public static List<String> newestNodesOverOp(ShipSkillData data, int opCostPerNode, int availableOp) {
        int spentOp = getSpentOp(data, opCostPerNode);
        if (spentOp <= availableOp) {
            return List.of();
        }
        String startingRoot = StartingRoots.resolveId(data);
        List<String> allocationOrder = new ArrayList<>(data.allocatedNodeIds);
        Set<String> heldBackNodeIds = new LinkedHashSet<>();
        for (int index = allocationOrder.size() - 1; index >= 0 && spentOp > availableOp; index--) {
            String nodeId = allocationOrder.get(index);
            if (!nodeId.equals(startingRoot) && !data.isFreeNode(nodeId)) {
                heldBackNodeIds.add(nodeId);
                spentOp -= opCostPerNode;
            }
        }
        SkillTreeTopology topology = SkillTree.topology();
        Set<String> strandedNodeIds = TreeReach.reachableAllocatedNodeIds(data, topology, startingRoot, Set.of());
        strandedNodeIds.removeAll(TreeReach.reachableAllocatedNodeIds(data, topology, startingRoot, heldBackNodeIds));
        heldBackNodeIds.addAll(strandedNodeIds);
        return List.copyOf(heldBackNodeIds);
    }

    public static ShipSkillData withoutNodes(ShipSkillData data, Collection<String> heldBackNodeIds) {
        ShipSkillData copy = data.fullCopy();
        for (String nodeId : heldBackNodeIds) {
            copy.allocatedNodeIds.remove(nodeId);
            copy.release(nodeId);
            copy.forgetIntegration(nodeId);
        }
        return copy;
    }

    public static ShipSkillData planningCopy(ShipSkillData data) {
        ShipSkillData copy = releaseCopy(data);
        copy.bankedFreeAllocations = 0;
        return copy;
    }

    private static ShipSkillData releaseCopy(ShipSkillData data) {
        ShipSkillData copy = data.fullCopy();
        copy.startingRootId = StartingRoots.resolveId(data);
        return copy;
    }

    public static Set<String> previewRelease(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Consumer<ShipSkillData> change) {
        ShipSkillData copy = releaseCopy(data);
        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(copy, topology, satisfiedRootId);
        change.accept(copy);
        releaseNewlyStranded(copy, topology, satisfiedRootId, reachableBefore);
        Set<String> released = new LinkedHashSet<>(data.allocatedNodeIds);
        released.removeAll(copy.allocatedNodeIds);
        return released;
    }

    public static int opNodesReturnedBy(ShipSkillData data, Collection<String> releasedNodeIds) {
        String startingRoot = StartingRoots.resolveId(data);
        int charged = 0;
        for (String nodeId : releasedNodeIds) {
            boolean spentFreeAllocationOrOp = !data.isFreeNode(nodeId) || data.freeNodeIds().contains(nodeId);
            if (data.isAllocated(nodeId) && spentFreeAllocationOrOp && !nodeId.equals(startingRoot)) {
                charged++;
            }
        }
        return Math.min(charged, paidNodeCount(data));
    }

    public static ReleasedNodes release(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Collection<SkillNode> nodes) {
        return releaseWithStranded(data, topology, satisfiedRootId, () -> nodes.forEach(node -> releaseNode(data, node)));
    }

    public static ReleasedNodes releaseWithStranded(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Runnable deallocation) {
        Set<String> allocatedBefore = new LinkedHashSet<>(data.allocatedNodeIds);
        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(data, topology, satisfiedRootId);
        deallocation.run();
        if (data.allocatedNodeIds.containsAll(allocatedBefore)) {
            return ReleasedNodes.NONE;
        }
        deallocateUnreachable(data, topology, satisfiedRootId, node -> reachableBefore.contains(node.getId()));
        return takeReleased(data, allocatedBefore);
    }

    public static void releaseNode(ShipSkillData data, SkillNode node) {
        if (!data.isAllocated(node.getId())) {
            return;
        }
        if (ShipTreeLinks.anchorSocket(data, node.getId()) != null) {
            deallocateAnchorExit(data, node);
        } else {
            deallocate(data, node);
        }
    }

    private static void deallocateAnchorExit(ShipSkillData data, SkillNode exit) {
        data.revision++;
        ItemCostLedger.ensure(data);
        data.allocatedNodeIds.remove(exit.getId());
        data.release(exit.getId());
    }

    public static ReleasedNodes releaseNewlyStranded(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Set<String> reachableBefore) {
        return releaseUnreachable(data, topology, satisfiedRootId, node -> reachableBefore.contains(node.getId()));
    }

    public static ReleasedNodes releaseUnreachable(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId) {
        return releaseUnreachable(data, topology, satisfiedRootId, node -> true);
    }

    public static ReleasedNodes releaseUnreachable(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Predicate<SkillNode> releasable) {
        Set<String> allocatedBefore = new LinkedHashSet<>(data.allocatedNodeIds);
        deallocateUnreachable(data, topology, satisfiedRootId, releasable);
        return takeReleased(data, allocatedBefore);
    }

    private static ReleasedNodes takeReleased(ShipSkillData data, Set<String> allocatedBefore) {
        allocatedBefore.removeAll(data.allocatedNodeIds);
        if (allocatedBefore.isEmpty()) {
            return ReleasedNodes.NONE;
        }
        return new ReleasedNodes(List.copyOf(allocatedBefore), ItemCostLedger.takePaidItemCosts(data, allocatedBefore));
    }

    private static void deallocateUnreachable(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Predicate<SkillNode> releasable) {
        if (satisfiedRootId == null || !data.isAllocated(satisfiedRootId)) {
            return;
        }
        for (String nodeId : ungrantedFreeNodeIds(data)) {
            SkillNode node = topology.node(nodeId);
            if (node != null && releasable.test(node)) {
                deallocate(data, node);
            }
        }
        Set<String> reachable = TreeReach.reachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
        for (String nodeId : List.copyOf(data.allocatedNodeIds)) {
            SkillNode node = topology.node(nodeId);
            if (node != null && data.isAllocated(nodeId) && !reachable.contains(nodeId) && !nodeId.equals(satisfiedRootId) && releasable.test(node)) {
                deallocate(data, node);
            }
        }
    }

    public static List<String> trimPaidNodes(ShipSkillData data, Map<String, SkillNode> tree, SkillTreeTopology topology) {
        data.revision++;
        String startingRoot = StartingRoots.resolveId(data, tree.values());
        List<String> removedNodeIds = new ArrayList<>();
        while (paidNodeCount(data) > 0) {
            if (FreeAllocations.spendBankedOnNewestPaidNode(data, startingRoot)) {
                continue;
            }
            SkillNode removable = newestRemovableNode(data, tree, topology, startingRoot, nodeId -> true);
            if (removable == null) {
                break;
            }
            deallocateKeepingFreeAllocations(data, removable);
            removedNodeIds.add(removable.getId());
        }
        return removedNodeIds;
    }

    static SkillNode newestRemovableNode(ShipSkillData data, Map<String, SkillNode> tree, SkillTreeTopology topology, String startingRoot,
                                         Predicate<String> candidate) {
        List<String> order = new ArrayList<>(data.allocatedNodeIds);
        for (int i = order.size() - 1; i >= 0; i--) {
            String nodeId = order.get(i);
            SkillNode node = tree.get(nodeId);
            if (node != null && candidate.test(nodeId) && !nodeId.equals(startingRoot) && !data.pairGrantedNodeIds().contains(nodeId)
                    && ShipTreeLinks.anchorPartner(data, nodeId) == null && !ShipTreeLinks.isGrantHeld(data, nodeId)
                    && !ShipTreeLinks.grantedNodesBySocket(data).containsKey(nodeId) && !AiSubsystemNodes.isAiSubsystemNodeId(nodeId)
                    && TreeReach.canDeallocate(data, node, topology, startingRoot)) {
                return node;
            }
        }
        return null;
    }

    public static void allocate(ShipSkillData data, SkillNode node, SkillType option, int opCost) {
        boolean rewritten = DoctrineOverrides.replacementType(data, node) != null;
        SkillType storedOption = option != null || !rewritten ? option : firstOption(node.getType());
        if (storedOption != null) {
            selectOption(data, node, storedOption, opCost);
        } else {
            allocate(data, node, opCost);
        }
        if (rewritten) {
            data.replacementAllocatedNodeIds().add(node.getId());
        }
    }

    static SkillType firstOption(SkillType type) {
        for (String optionId : type.getChoiceOptionIds()) {
            SkillType option = SkillTree.getType(optionId);
            if (option != null) {
                return option;
            }
        }
        return null;
    }

    public static void allocate(ShipSkillData data, SkillNode node, int opCost) {
        data.revision++;
        ItemCostLedger.discard(data, node.getId());
        data.allocatedNodeIds.add(node.getId());
        data.clearGhostedItem(node.getId());
        data.charge(node.getId(), opCost);

        String pairedId = ShipTreeLinks.wormholePartner(data, node);
        if (pairedId != null && !data.isAllocated(pairedId)) {
            ItemCostLedger.discard(data, pairedId);
            data.allocatedNodeIds.add(pairedId);
            data.pairGrantedNodeIds().add(pairedId);
        }
    }

    public static void deallocate(ShipSkillData data, SkillNode node) {
        int bankedBefore = data.bankedFreeAllocations;
        deallocateKeepingFreeAllocations(data, node);
        FreeAllocations.moveReturnedOntoPaidNodes(data, data.bankedFreeAllocations - bankedBefore);
    }

    static void deallocateKeepingFreeAllocations(ShipSkillData data, SkillNode node) {
        String pairedId = ShipTreeLinks.wormholePartner(data, node);
        data.revision++;
        ItemCostLedger.ensure(data);
        data.allocatedNodeIds.remove(node.getId());
        releaseKeepingGhost(data, node);

        if (pairedId != null && data.allocatedNodeIds.remove(pairedId)) {
            data.release(pairedId);
        }
    }

    private static void releaseKeepingGhost(ShipSkillData data, SkillNode node) {
        String socketedItemId = node.getType().getTier() == SkillTier.SOCKET ? data.getSocketedItem(node.getId()) : null;
        data.release(node.getId());
        if (socketedItemId != null) {
            data.ghostItem(node.getId(), socketedItemId);
        }
    }

    public static List<String> resetAllocations(ShipSkillData data) {
        data.revision++;
        ItemCostLedger.ensure(data);
        List<String> released = new ArrayList<>(data.allocatedNodeIds);
        released.addAll(data.getDormantNodeIds());
        released.forEach(data::release);
        data.allocatedNodeIds.clear();
        if (data.dormantNodeIds != null) {
            data.dormantNodeIds.clear();
        }
        data.freeNodeIds().clear();
        data.pairGrantedNodeIds().clear();
        if (data.subroutineGrantedNodeIds != null) {
            data.subroutineGrantedNodeIds.clear();
        }
        if (data.fleetGrantNodeIds != null) {
            data.fleetGrantNodeIds.clear();
        }
        if (data.choiceSelections != null) {
            data.choiceSelections.clear();
        }
        data.startingRootId = null;
        return released;
    }

    public static List<String> resetProgress(ShipSkillData data) {
        List<String> released = resetAllocations(data);
        data.level = 0;
        data.xp = 0f;
        data.bankedFreeAllocations = 0;
        data.pendingTemplateFreeAllocations = 0;
        return released;
    }
}
