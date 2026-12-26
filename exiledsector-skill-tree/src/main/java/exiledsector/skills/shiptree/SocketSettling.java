package exiledsector.skills.shiptree;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.AiSubsystemAccess;
import exiledsector.skills.HullForms;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.LogisticsDocking;
import exiledsector.skills.allocation.ReleasedNodes;
import exiledsector.skills.progression.ShipLevelConfig;

import java.util.LinkedHashSet;
import java.util.Set;

public final class SocketSettling {

    private SocketSettling() {
    }

    public static boolean settle(ShipSkillData data, ShipVariantAPI variant, ShipFacts shipFacts, String satisfiedRootId) {
        boolean changed = !ShipTrees.openAnchorWormholes(data, ShipLevelConfig.maxAllocatedNodes()).isEmpty();
        changed |= grantSocketedNodes(data, shipFacts, satisfiedRootId);
        HullForms.bindHull(data, variant);
        changed |= AiSubsystemNodes.sync(data, AiSubsystemAccess.of(variant, data).isFree());
        return changed;
    }

    private static boolean grantSocketedNodes(ShipSkillData data, ShipFacts shipFacts, String satisfiedRootId) {
        ReleasedNodes ungranted = ShipTrees.releaseUngrantedFreeNodes(data, SkillTree.topology(), satisfiedRootId);
        ungranted.refundToPlayer();
        boolean changed = !ungranted.isEmpty();
        Set<String> grantedNodeIds = new LinkedHashSet<>();
        ShipTreeLinks.grantedNodesBySocket(data).values().forEach(grantedNodeIds::addAll);
        AllocationCheck gate = null;
        for (String grantedNodeId : grantedNodeIds) {
            SkillNode grantedNode = SkillTree.get(grantedNodeId);
            if (grantedNode == null || data.isAllocated(grantedNodeId)) {
                continue;
            }
            if (gate == null) {
                gate = grantGate(data, shipFacts, satisfiedRootId);
            }
            if (gate.grant(grantedNode).allowed()) {
                ShipTrees.allocateGranted(data, grantedNode);
                changed = true;
                gate = null;
            }
        }
        return changed;
    }

    private static AllocationCheck grantGate(ShipSkillData data, ShipFacts shipFacts, String satisfiedRootId) {
        AllocationCheck.Budget budget = new AllocationCheck.Budget(0, 0, ShipLevelConfig.maxAllocatedNodes());
        return AllocationCheck.forPlayerShip(data, shipFacts, satisfiedRootId, budget, null, LogisticsDocking.canChangeNow());
    }
}
