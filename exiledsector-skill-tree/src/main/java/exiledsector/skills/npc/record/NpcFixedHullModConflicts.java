package exiledsector.skills.npc.record;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class NpcFixedHullModConflicts {

    private NpcFixedHullModConflicts() {
    }

    public static String release(String treeTag, Set<String> fixedHullModIds) {
        if (fixedHullModIds.isEmpty()) {
            return treeTag;
        }
        ShipSkillData shipData = NpcTreeTag.decode(treeTag);
        if (shipData == null) {
            return treeTag;
        }
        List<SkillNode> clashingNodes = clashingNodes(shipData, fixedHullModIds);
        if (clashingNodes.isEmpty()) {
            return treeTag;
        }
        SkillTreeTopology topology = SkillTree.topology();
        String rootId = StartingRoots.resolveId(shipData);
        for (SkillNode clashingNode : clashingNodes) {
            ShipTrees.release(shipData, topology, rootId, RespecPlan.of(shipData, topology, rootId, clashingNode));
        }
        return NpcTreeTag.encode(shipData, NpcTreeTag.roleId(treeTag));
    }

    private static List<SkillNode> clashingNodes(ShipSkillData shipData, Set<String> fixedHullModIds) {
        List<SkillNode> clashingNodes = new ArrayList<>();
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            if (!shipData.isFleetGranted(allocated.node().getId()) && !Collections.disjoint(allocated.exclusiveHullModIds(), fixedHullModIds)) {
                clashingNodes.add(allocated.node());
            }
        }
        return clashingNodes;
    }
}
