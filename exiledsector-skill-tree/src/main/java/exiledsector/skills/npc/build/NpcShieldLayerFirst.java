package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.ship.NpcRoleFact;

import java.util.ArrayList;
import java.util.List;

final class NpcShieldLayerFirst {

    static final String HARDENED_SHIELDS = "hardened_shields";

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcNodeScoring scoring;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;

    NpcShieldLayerFirst(NpcBuildContext context, NpcNodeBudget budget, NpcNodeScoring scoring, NpcPathfinder pathfinder, NpcPathAllocator allocator) {
        this.context = context;
        this.budget = budget;
        this.scoring = scoring;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
    }

    boolean takeNext() {
        if (!context.identity().layers().contains(NpcDefenceLayer.SHIELD) || NpcRoleFact.SHIELD.valueFor(context.profile(), context.weaponShare()) <= 0f
                || !budget.canGrow() || context.layerNodes(NpcDefenceLayer.SHIELD) >= wantedShieldNodes()) {
            return false;
        }
        int allowance = Math.min(budget.remaining(), (int) Math.floor(budget.total() * NpcTargetingCore.MAX_BUDGET_SHARE));
        if (allowance <= 0) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(allowance);
        List<String> candidates = new ArrayList<>();
        for (String nodeId : reach.reached()) {
            SkillNode node = context.node(nodeId);
            SkillType effectiveType = AllocatedNode.planned(node, reach.option(nodeId)).effectiveType();
            if (NpcGoalTier.isGoal(node.getType().getTier()) && !context.isRejected(nodeId) && budget.affordable(reach, nodeId, allowance)
                    && context.identity().layersServedBy(effectiveType).contains(NpcDefenceLayer.SHIELD) && !scoring.shuns(node, reach.option(nodeId))) {
                candidates.add(nodeId);
            }
        }
        if (candidates.stream().anyMatch(this::isHardenedShields)) {
            candidates.removeIf(nodeId -> !isHardenedShields(nodeId));
        }
        String pickedNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> scoring.sharpened(scoring.value(reach, nodeId)), context.random());
        return pickedNodeId != null && allocator.allocateOrReject(reach, pickedNodeId, NpcBuildStep.SHIELD_LAYER, NpcBuildStep.PATH_TO_GOAL);
    }

    private int wantedShieldNodes() {
        return (int) Math.ceil(context.layerShare(NpcDefenceLayer.SHIELD) * budget.total());
    }

    private boolean isHardenedShields(String nodeId) {
        return HARDENED_SHIELDS.equals(context.node(nodeId).getType().getId());
    }
}
