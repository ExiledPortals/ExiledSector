package exiledsector.skills.shiptree;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

public final class StartingRoots {

    private StartingRoots() {
    }

    public static String resolveId(ShipSkillData data) {
        if (data.startingRootId == null) {
            data.startingRootId = firstAllocatedRootId(data, SkillTree.topology().rootIds());
        }
        return data.startingRootId;
    }

    public static String resolveId(ShipSkillData data, Collection<SkillNode> allNodes) {
        if (data.startingRootId == null) {
            data.startingRootId = firstAllocatedRootId(data, SkillTreeTopology.rootIdsOf(allNodes));
        }
        return data.startingRootId;
    }

    private static String firstAllocatedRootId(ShipSkillData data, Set<String> rootIds) {
        for (String allocatedId : data.allocatedNodeIds) {
            if (rootIds.contains(allocatedId)) {
                return allocatedId;
            }
        }
        return null;
    }

    public static boolean choose(ShipSkillData data, SkillNode root) {
        data.revision++;
        if (data.startingRootId != null || root.getType().getTier() != SkillTier.ROOT) {
            return false;
        }
        data.startingRootId = root.getId();
        ShipTrees.allocate(data, root, 0);
        return true;
    }

    public static boolean canUnchoose(ShipSkillData data) {
        return data.startingRootId != null && data.allocatedNodeIds.contains(data.startingRootId)
                && ResearchStationNodes.holdsOnlyFreeStationNodesBeside(data, data.startingRootId);
    }

    public static boolean unchoose(ShipSkillData data) {
        data.revision++;
        if (!canUnchoose(data)) {
            return false;
        }
        ResearchStationNodes.releaseStation(data);
        ItemCostLedger.ensure(data);
        data.allocatedNodeIds.remove(data.startingRootId);
        data.release(data.startingRootId);
        data.startingRootId = null;
        return true;
    }

    public static boolean isLost(ShipSkillData data, Map<String, SkillNode> tree) {
        if (data.startingRootId == null) {
            return !data.allocatedNodeIds.isEmpty() && firstAllocatedRootId(data, SkillTreeTopology.rootIdsOf(tree.values())) == null;
        }
        SkillNode root = tree.get(data.startingRootId);
        return root == null || root.getType().getTier() != SkillTier.ROOT;
    }
}
