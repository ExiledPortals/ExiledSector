package exiledsector.skills.shiptree;

import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ShipTreeRenames {

    private ShipTreeRenames() {
    }

    public static boolean replaceNode(ShipSkillData data, String oldId, String newId) {
        data.revision++;
        boolean dormant = data.getDormantNodeIds().contains(oldId);
        if ((!dormant && !data.allocatedNodeIds.contains(oldId)) || data.allocatedNodeIds.contains(newId) || data.getDormantNodeIds().contains(newId)) {
            return false;
        }
        ItemCostLedger.ensure(data);
        Set<String> holdingNodeIds = dormant ? data.dormantNodeIds : data.allocatedNodeIds;
        List<String> order = new ArrayList<>(holdingNodeIds);
        holdingNodeIds.clear();
        order.forEach(id -> holdingNodeIds.add(id.equals(oldId) ? newId : id));
        if (data.freeNodeIds().remove(oldId)) {
            data.freeNodeIds().add(newId);
        }
        if (data.pairGrantedNodeIds().remove(oldId)) {
            data.pairGrantedNodeIds().add(newId);
        }
        if (data.subroutineGrantedNodeIds != null && data.subroutineGrantedNodeIds.remove(oldId)) {
            data.subroutineGrantedNodeIds.add(newId);
        }
        if (data.replacementAllocatedNodeIds != null && data.replacementAllocatedNodeIds.remove(oldId)) {
            data.replacementAllocatedNodeIds.add(newId);
        }
        renameIn(data.integratedNodeIds, oldId, newId);
        renameKey(data.integrationStoryPoints, oldId, newId);
        if (oldId.equals(data.startingRootId)) {
            data.startingRootId = newId;
        }
        SkillItemCost movedCharge = ItemCostLedger.takePaidItemCost(data, oldId);
        if (movedCharge != null) {
            ItemCostLedger.recordPaidItemCost(data, newId, movedCharge);
        }
        carryOptionOver(data, oldId, newId);
        data.unsocketItem(oldId);
        return true;
    }

    public static boolean renameNode(ShipSkillData data, String oldId, String newId) {
        if (!holdsNode(data, oldId) || data.allocatedNodeIds.contains(newId) || data.getDormantNodeIds().contains(newId)) {
            return false;
        }
        data.revision++;
        ItemCostLedger.ensure(data);
        renameIn(data.allocatedNodeIds, oldId, newId);
        renameIn(data.dormantNodeIds, oldId, newId);
        renameIn(data.freeNodeIds, oldId, newId);
        renameIn(data.pairGrantedNodeIds, oldId, newId);
        renameIn(data.subroutineGrantedNodeIds, oldId, newId);
        renameIn(data.fleetGrantNodeIds, oldId, newId);
        renameIn(data.replacementAllocatedNodeIds, oldId, newId);
        renameIn(data.integratedNodeIds, oldId, newId);
        renameKey(data.integrationStoryPoints, oldId, newId);
        if (oldId.equals(data.startingRootId)) {
            data.startingRootId = newId;
        }
        renameKey(data.choiceSelections, oldId, newId);
        if (data.choiceSelections != null) {
            data.choiceSelections.computeIfPresent(newId, (nodeId, optionId) -> NodeReplacements.currentTypeId(optionId));
        }
        renameKey(data.socketedItems, oldId, newId);
        renameKey(data.paidItemCostIds, oldId, newId);
        renameKey(data.paidItemCostQuantities, oldId, newId);
        return true;
    }

    private static boolean holdsNode(ShipSkillData data, String nodeId) {
        return data.allocatedNodeIds.contains(nodeId) || data.getDormantNodeIds().contains(nodeId) || data.isFreeNode(nodeId)
                || data.isFleetGranted(nodeId) || nodeId.equals(data.startingRootId) || data.getChoiceSelection(nodeId) != null
                || data.getSocketedItem(nodeId) != null || (data.paidItemCostIds != null && data.paidItemCostIds.containsKey(nodeId))
                || (data.replacementAllocatedNodeIds != null && data.replacementAllocatedNodeIds.contains(nodeId)) || data.isIntegrated(nodeId);
    }

    private static void renameIn(Set<String> nodeIds, String oldId, String newId) {
        if (nodeIds == null || !nodeIds.contains(oldId)) {
            return;
        }
        List<String> order = new ArrayList<>(nodeIds);
        nodeIds.clear();
        order.forEach(id -> nodeIds.add(id.equals(oldId) ? newId : id));
    }

    private static <V> void renameKey(Map<String, V> byNodeId, String oldId, String newId) {
        if (byNodeId == null || !byNodeId.containsKey(oldId)) {
            return;
        }
        Map<String, V> order = new LinkedHashMap<>(byNodeId);
        byNodeId.clear();
        order.forEach((id, value) -> byNodeId.put(id.equals(oldId) ? newId : id, value));
    }

    private static void carryOptionOver(ShipSkillData data, String oldId, String newId) {
        String oldOptionId = data.choiceSelections == null ? null : NodeReplacements.currentTypeId(data.choiceSelections.remove(oldId));
        SkillNode replacement = SkillTree.getDeclared(newId);
        if (replacement == null || !replacement.getType().isChoice()) {
            return;
        }
        SkillType option = oldOptionId != null && replacement.getType().getChoiceOptionIds().contains(oldOptionId) ? SkillTree.getType(oldOptionId)
                : ShipTrees.firstOption(replacement.getType());
        if (option != null) {
            if (data.choiceSelections == null) data.choiceSelections = new LinkedHashMap<>();
            data.choiceSelections.put(newId, option.getId());
        }
    }

    public static List<String> forgetUnknownNodes(ShipSkillData data, Map<String, SkillNode> tree, Map<String, SkillNode> declaredTree, Map<String, SkillType> types) {
        data.revision++;
        ItemCostLedger.ensure(data);
        int bankedBefore = data.bankedFreeAllocations;
        List<String> forgotten = new ArrayList<>();
        for (String nodeId : List.copyOf(data.getDormantNodeIds())) {
            SkillNode declaredNode = declaredTree.get(nodeId);
            if (declaredNode == null || hasInvalidOption(data, declaredNode, types)) {
                data.dormantNodeIds.remove(nodeId);
                data.release(nodeId);
                forgotten.add(nodeId);
            }
        }
        for (String nodeId : List.copyOf(data.allocatedNodeIds)) {
            SkillNode node = tree.get(nodeId);
            SkillNode declaredNode = declaredTree.get(nodeId);
            if (node == null && declaredNode != null && !hasInvalidOption(data, declaredNode, types)) {
                data.allocatedNodeIds.remove(nodeId);
                data.dormantNodeIds().add(nodeId);
            } else if (node == null || hasInvalidOption(data, node, types)) {
                data.allocatedNodeIds.remove(nodeId);
                data.release(nodeId);
                forgotten.add(nodeId);
            } else {
                if (!node.getType().isChoice() && data.choiceSelections != null) {
                    data.choiceSelections.remove(nodeId);
                }
                if (!node.getType().getTier().holdsItem()) {
                    data.unsocketItem(nodeId);
                }
            }
        }
        FreeAllocations.moveReturnedOntoPaidNodes(data, data.bankedFreeAllocations - bankedBefore, StartingRoots.resolveId(data, tree.values()));
        return forgotten;
    }

    private static boolean hasInvalidOption(ShipSkillData data, SkillNode node, Map<String, SkillType> types) {
        return node.getType().isChoice() && NodeEligibility.optionProblem(node.getType(), NodeReplacements.currentTypeId(data.getChoiceSelection(node.getId())), types::get) != null;
    }
}
