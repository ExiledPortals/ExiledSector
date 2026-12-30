package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.subroutine.doctrine.DoctrineArchives;

import java.util.List;
import java.util.Map;

public final class IntegratedNodes {

    private IntegratedNodes() {
    }

    public static boolean canIntegrate(ShipSkillData data, SkillNode node) {
        return data != null && node != null && (data.isAllocated(node.getId()) || ResearchStationNodes.isStation(node))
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

    /*
     * @sps integrated-nodes.cost-of-last
     * @what Sum the current integration costs for a refund, starting at the most recent integration.
     * @params integratedCount - Number of integrated nodes before removal.
     * @params removedCount - Number of most recent integrations to refund.
     * @returns Sum of costs for the requested removals, stopping at the first integration. Zero if none qualify.
     * @sideEffects Reads the current integration cost mode.
     */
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
        int integratedCount = data.getIntegratedNodeIds().size();
        int removedCount = 0;
        for (String nodeId : List.copyOf(data.getIntegratedNodeIds())) {
            SkillNode node = declaredNodesById.get(nodeId);
            boolean applicable = node != null && node.getType() != null && canBecomeIntegrable(node.getType());
            if (!applicable && data.forgetIntegration(nodeId)) {
                removedCount++;
            }
        }
        return costOfLast(integratedCount, removedCount);
    }

    private static boolean canBecomeIntegrable(SkillType declaredType) {
        return declaredType.isIntegrable() || declaredType.isChoice() || DoctrineArchives.rewritesIntoIntegrable(declaredType.getTier());
    }
}
