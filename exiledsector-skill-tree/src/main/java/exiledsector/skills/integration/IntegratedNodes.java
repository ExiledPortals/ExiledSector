package exiledsector.skills.integration;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.doctrine.DoctrineArchives;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class IntegratedNodes {

    private IntegratedNodes() {
    }

    public static boolean canIntegrate(ShipSkillData data, SkillNode node) {
        return data != null && node != null && (data.isAllocated(node.getId()) || AiSubsystemNodes.isIntegrationNode(node))
                && !data.isIntegrated(node.getId()) && node.resolveEffectiveType(data).isIntegrable();
    }

    public static boolean isIntegrated(ShipSkillData data, String nodeId, SkillType effectiveType) {
        return data != null && effectiveType != null && effectiveType.isIntegrable() && data.isIntegrated(nodeId);
    }

    public static List<SkillTypeEffect> effectsFor(ShipSkillData data, String nodeId, SkillType effectiveType, HullSize hullSize) {
        return effectiveType.effectsFor(hullSize, isIntegrated(data, nodeId, effectiveType));
    }

    public static int nextCost(ShipSkillData data) {
        return IntegrationCostSetting.mode().costOf(data.getIntegratedNodeIds().size() + 1);
    }

    public static int refundFor(ShipSkillData data, Collection<String> removedNodeIds) {
        int refund = 0;
        int unrecordedCount = 0;
        int unrecordedRemovedCount = 0;
        for (String nodeId : data.getIntegratedNodeIds()) {
            Integer storyPointsSpent = data.storyPointsSpentIntegrating(nodeId);
            boolean removed = removedNodeIds.contains(nodeId);
            if (storyPointsSpent != null) {
                refund += removed ? storyPointsSpent : 0;
            } else {
                unrecordedCount++;
                unrecordedRemovedCount += removed ? 1 : 0;
            }
        }
        return refund + costOfLast(unrecordedCount, unrecordedRemovedCount);
    }

    public static int costOfLast(int integratedCount, int removedCount) {
        IntegrationCostSetting.Mode mode = IntegrationCostSetting.mode();
        int refund = 0;
        for (int integrationNumber = integratedCount; integrationNumber > integratedCount - removedCount && integrationNumber > 0;
             integrationNumber--) {
            refund += mode.costOf(integrationNumber);
        }
        return refund;
    }

    public static int forgetInapplicable(ShipSkillData data, Map<String, SkillNode> declaredNodesById) {
        List<String> inapplicableNodeIds = new ArrayList<>();
        for (String nodeId : data.getIntegratedNodeIds()) {
            SkillNode node = declaredNodesById.get(nodeId);
            if (node == null || node.getType() == null || !canBecomeIntegrable(node.getType())) {
                inapplicableNodeIds.add(nodeId);
            }
        }
        int refund = refundFor(data, inapplicableNodeIds);
        inapplicableNodeIds.forEach(data::forgetIntegration);
        return refund;
    }

    private static boolean canBecomeIntegrable(SkillType declaredType) {
        return declaredType.isIntegrable() || declaredType.isChoice() || DoctrineArchives.rewritesIntoIntegrable(declaredType.getTier());
    }
}
