package exiledsector.skills.npc.build;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcNodeTags;

import java.util.ArrayList;
import java.util.List;

final class NpcPathAllocator {

    private final NpcBuildContext context;
    private final NpcPathfinder pathfinder;
    private final NpcFit fit;
    private final NpcNodeBudget budget;
    private final NpcFactionVolume factionVolume;

    NpcPathAllocator(NpcBuildContext context, NpcPathfinder pathfinder, NpcFit fit, NpcNodeBudget budget, NpcFactionVolume factionVolume) {
        this.context = context;
        this.pathfinder = pathfinder;
        this.fit = fit;
        this.budget = budget;
        this.factionVolume = factionVolume;
    }

    boolean allocateOrReject(NpcReach reach, String targetId, String goalOutcome, String pathOutcome) {
        boolean allocated = allocate(reach, targetId, goalOutcome, pathOutcome);
        if (!allocated) {
            context.reject(targetId);
        }
        return allocated;
    }

    private boolean allocate(NpcReach reach, String targetId, String goalOutcome, String pathOutcome) {
        List<NpcPathStep> pathSteps = reach.pathTo(targetId);
        if (hasInternalConflict(pathSteps) || !context.routeKeepsSupplementShare(pathSteps)) {
            return false;
        }
        ShipSkillData shipData = context.shipData();
        int stepsBefore = context.steps().size();
        List<NpcPathStep> placedSteps = new ArrayList<>();
        boolean anchoredInPath = false;
        for (int i = 0; i < pathSteps.size(); i++) {
            NpcPathStep step = pathSteps.get(i);
            String nodeId = step.node().getId();
            String outcome = i == pathSteps.size() - 1 ? goalOutcome : pathOutcome;
            if (step.wormholeExit()) {
                if (!shipData.isAllocated(nodeId)) {
                    if (!factionVolume.socketAnchor(reach.parent(nodeId))) {
                        undo(placedSteps, stepsBefore, anchoredInPath);
                        return false;
                    }
                    anchoredInPath = true;
                }
                context.log(nodeId, NpcBuildStep.WORMHOLE_EXIT);
                continue;
            }
            if (!placedSteps.isEmpty() && !pathfinder.placeable(step, fit.stateFor(reach.fitInstalled()))) {
                undo(placedSteps, stepsBefore, anchoredInPath);
                return false;
            }
            placedSteps.add(step);
            if (step.option() != null) {
                ShipTrees.selectOption(shipData, step.node(), step.option(), fit.opCostPerNode());
            } else {
                ShipTrees.allocate(shipData, step.node(), fit.opCostPerNode());
            }
            budget.spend();
            context.log(nodeId, budget.spentPastFreeNodes() ? outcome + NpcBuildStep.FREED_OP_SUFFIX : outcome);
        }
        commit(placedSteps);
        return true;
    }

    private void commit(List<NpcPathStep> placedSteps) {
        for (NpcPathStep step : placedSteps) {
            SkillType effectiveType = AllocatedNode.planned(step.node(), step.option()).effectiveType();
            context.momentum().record(effectiveType);
            context.recordPlaced(step.node(), effectiveType);
            factionVolume.recordTaken(step.node());
        }
        budget.passHalfwayIfReached();
    }

    private void undo(List<NpcPathStep> placedSteps, int stepsBefore, boolean anchoredInPath) {
        for (int i = placedSteps.size() - 1; i >= 0; i--) {
            ShipTrees.deallocate(context.shipData(), placedSteps.get(i).node());
            budget.refund();
        }
        if (anchoredInPath) {
            factionVolume.releaseSocketedAnchor();
        }
        context.forgetStepsFrom(stepsBefore);
    }

    private static boolean hasInternalConflict(List<NpcPathStep> pathSteps) {
        for (int i = 0; i < pathSteps.size(); i++) {
            for (int j = i + 1; j < pathSteps.size(); j++) {
                NpcPathStep earlierStep = pathSteps.get(i);
                NpcPathStep laterStep = pathSteps.get(j);
                AllocatedNode earlier = AllocatedNode.planned(earlierStep.node(), earlierStep.option());
                AllocatedNode later = AllocatedNode.planned(laterStep.node(), laterStep.option());
                if (earlier.isExclusiveWith(later) || opposedGoals(earlierStep, earlier, laterStep, later)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean opposedGoals(NpcPathStep earlierStep, AllocatedNode earlier, NpcPathStep laterStep, AllocatedNode later) {
        return NpcGoalTier.isGoal(earlierStep.node().getType().getTier()) && NpcGoalTier.isGoal(laterStep.node().getType().getTier())
                && NpcNodeTags.opposed(earlier.effectiveType(), later.effectiveType());
    }
}
