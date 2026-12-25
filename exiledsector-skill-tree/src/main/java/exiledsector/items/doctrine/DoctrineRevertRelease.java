package exiledsector.items.doctrine;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.allocation.ReleasedNodes;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.SkillType;
import exiledsector.effectsource.PlayerShipFacts;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

public final class DoctrineRevertRelease {

    private static final Logger LOG = Logger.getLogger(DoctrineRevertRelease.class);

    private DoctrineRevertRelease() {
    }

    public static boolean release(FleetMemberAPI member) {
        ShipSkillData shipData = ShipSkillDataManager.find(member.getId());
        if (shipData == null || shipData.getReplacementAllocatedNodeIds().isEmpty()) {
            return false;
        }
        ReleasedNodes released = release(shipData, PlayerShipFacts.of(member, member.getVariant()), SkillTree.topology(),
                StartingRoots.resolveId(shipData));
        if (released.nodeIds().isEmpty()) {
            return false;
        }
        released.refundToPlayer();
        LOG.info(ExiledSector.LOG_PREFIX + "Released nodes of ship " + member.getId() + " that were allocated as doctrine replacements and whose originals"
                + " are not allowed on it: " + released.nodeIds());
        return true;
    }

    public static ReleasedNodes release(ShipSkillData shipData, ShipFacts shipFacts, SkillTreeTopology topology, String rootId) {
        if (shipData.getReplacementAllocatedNodeIds().isEmpty()) {
            return ReleasedNodes.NONE;
        }
        DoctrineOverrides.bindShipFacts(shipData, () -> shipFacts);
        List<SkillNode> reverted = new ArrayList<>();
        for (String nodeId : List.copyOf(shipData.getReplacementAllocatedNodeIds())) {
            SkillNode node = SkillTree.get(nodeId);
            if (node == null || !shipData.isAllocated(nodeId) && !shipData.getDormantNodeIds().contains(nodeId)) {
                shipData.keepAsOriginal(nodeId);
            } else if (shipData.isAllocated(nodeId) && DoctrineOverrides.replacementType(shipData, node) == null) {
                reverted.add(node);
            }
        }
        if (reverted.isEmpty()) {
            return ReleasedNodes.NONE;
        }
        return ShipTrees.releaseWithStranded(shipData, topology, rootId, () -> {
            for (SkillNode node : reverted) {
                if (allowedAsOriginal(shipData, shipFacts, node)) {
                    shipData.keepAsOriginal(node.getId());
                } else {
                    ShipTrees.deallocate(shipData, node);
                }
            }
        });
    }

    private static boolean allowedAsOriginal(ShipSkillData shipData, ShipFacts shipFacts, SkillNode node) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.forShip(shipData, shipFacts, itemId -> 0d).withLogistics(null);
        SkillType option = NodeEligibility.validOption(node.getType(), shipData.getChoiceSelection(node.getId()));
        return NodeEligibility.check(node, option, eligibility.excluding(node.getId(), shipData)) == null;
    }
}
