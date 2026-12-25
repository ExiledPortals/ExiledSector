package exiledsector.skills.npc.build;

import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class NpcFleetGrants {

    private NpcFleetGrants() {
    }

    static void place(NpcBuildContext context, NpcFit fit, List<String> grantedNodeIds) {
        ShipSkillData shipData = context.shipData();
        for (String nodeId : grantedNodeIds) {
            SkillNode node = context.node(nodeId);
            if (node == null || shipData.isAllocated(nodeId)) {
                continue;
            }
            Set<String> strippable = new TreeSet<>(AllocatedNode.planned(node, null).exclusiveHullModIds());
            strippable.retainAll(fit.hullMods().removable());
            Set<String> fitInstalled = fit.currentInstalled();
            fitInstalled.removeAll(strippable);
            if (!ShipTrees.isFleetGrantable(node) || !fit.stateFor(fitInstalled).allows(node, null)) {
                context.log(nodeId, NpcBuildStep.GRANT_SKIPPED);
                continue;
            }
            ShipTrees.allocateFleetGrant(shipData, node);
            context.momentum().record(AllocatedNode.planned(node, null).effectiveType());
            fit.stripAll(strippable);
            context.log(nodeId, NpcBuildStep.GRANTED);
        }
    }
}
