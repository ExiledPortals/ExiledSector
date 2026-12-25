package exiledsector.skills.shiptree;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTreeTopology;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class FreeAllocations {

    private FreeAllocations() {
    }

    public static void refundBankedAsOp(ShipSkillData data, Collection<SkillNode> allNodes) {
        if (data.bankedFreeAllocations > 0) {
            spendBankedOnNewestPaidNode(data, StartingRoots.resolveId(data, allNodes));
        }
    }

    public static boolean convertMostRecentAllocation(ShipSkillData data, Collection<SkillNode> allNodes) {
        return convertNewestPaidNodeToFree(data, StartingRoots.resolveId(data, allNodes));
    }

    public static List<String> trimToLevel(ShipSkillData data, Map<String, SkillNode> tree, SkillTreeTopology topology) {
        data.revision++;
        String startingRoot = StartingRoots.resolveId(data, tree.values());
        List<String> removedNodeIds = new ArrayList<>();
        data.bankedFreeAllocations = Math.max(0, Math.min(data.bankedFreeAllocations, data.level - data.freeNodeIds().size()));
        while (data.freeNodeIds().size() > data.level) {
            SkillNode removable = ShipTrees.newestRemovableNode(data, tree, topology, startingRoot, data.freeNodeIds()::contains);
            if (removable == null) {
                break;
            }
            ShipTrees.deallocateKeepingFreeAllocations(data, removable);
            data.bankedFreeAllocations = Math.max(0, data.bankedFreeAllocations - 1);
            removedNodeIds.add(removable.getId());
        }
        return removedNodeIds;
    }

    static boolean spendBankedOnNewestPaidNode(ShipSkillData data, String startingRoot) {
        if (data.bankedFreeAllocations <= 0 || !convertNewestPaidNodeToFree(data, startingRoot)) {
            return false;
        }
        data.bankedFreeAllocations--;
        return true;
    }

    private static boolean convertNewestPaidNodeToFree(ShipSkillData data, String startingRoot) {
        data.revision++;
        List<String> order = new ArrayList<>(data.allocatedNodeIds);
        for (int i = order.size() - 1; i >= 0; i--) {
            String nodeId = order.get(i);
            boolean alreadyFree = data.isFreeNode(nodeId);
            if (alreadyFree || nodeId.equals(startingRoot)) {
                continue;
            }
            data.freeNodeIds().add(nodeId);
            return true;
        }
        return false;
    }

    static void moveReturnedOntoPaidNodes(ShipSkillData data, int returnedFreeAllocations) {
        moveReturnedOntoPaidNodes(data, returnedFreeAllocations, StartingRoots.resolveId(data));
    }

    static void moveReturnedOntoPaidNodes(ShipSkillData data, int returnedFreeAllocations, String startingRoot) {
        int movedFreeAllocations = 0;
        while (movedFreeAllocations < returnedFreeAllocations && spendBankedOnNewestPaidNode(data, startingRoot)) {
            movedFreeAllocations++;
        }
    }
}
