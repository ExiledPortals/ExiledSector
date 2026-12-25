package exiledsector.skills.npc.build;

import exiledsector.data.WeightedPick;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.elite.NpcCriticalStrikeNodes;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcStationNodes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

final class NpcGoalPursuit {

    static final float PAYOFF_WEIGHT = 3f;
    static final int MAX_FIRST_GOALS = 2;
    private static final float UNBIASED = 1f;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcNodeScoring scoring;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private String payoffNodeId;
    private int firstGoalsTaken;

    NpcGoalPursuit(NpcBuildContext context, NpcNodeBudget budget, NpcNodeScoring scoring, NpcPathfinder pathfinder,
                   NpcPathAllocator allocator) {
        this.context = context;
        this.budget = budget;
        this.scoring = scoring;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
    }

    void pursuePayoff(NpcRole primaryRole) {
        if (primaryRole == null || !budget.canGrow()) {
            return;
        }
        NpcReach reach = pathfinder.searchCurrentFit(budget.remaining());
        List<String> candidates = goalCandidates(reach, budget.directionAllowance());
        String pickedNodeId = criticalStrikePayoff(primaryRole, reach, candidates);
        if (pickedNodeId != null) {
            allocatePayoff(reach, pickedNodeId);
            return;
        }
        candidates.removeIf(nodeId -> namedPayoff(primaryRole, reach, nodeId) && !anchorsOn(reach, nodeId));
        if (candidates.stream().anyMatch(nodeId -> namedPayoff(primaryRole, reach, nodeId))) {
            pickedNodeId = WeightedPick.pickOrUniform(candidates,
                    nodeId -> scoring.sharpened(payoffWeight(primaryRole, reach, nodeId)), context.random());
        } else {
            pickedNodeId = highestScoringAnchor(reach, candidates);
        }
        if (pickedNodeId != null) {
            allocatePayoff(reach, pickedNodeId);
        }
    }

    private void allocatePayoff(NpcReach reach, String pickedNodeId) {
        if (allocator.allocateOrReject(reach, pickedNodeId, NpcBuildStep.PAYOFF, NpcBuildStep.PATH_TO_PAYOFF)) {
            payoffNodeId = pickedNodeId;
        }
    }

    static boolean leadsWithCriticalStrikes(NpcEliteModifiers eliteModifiers, NpcRole primaryRole, NpcBuildIdentity.Frame frame) {
        return eliteModifiers.criticalStrikes() && primaryRole != null && primaryRole.criticalStrikePayoffs()
                && frame != NpcBuildIdentity.Frame.PURE_CARRIER;
    }

    private String criticalStrikePayoff(NpcRole primaryRole, NpcReach reach, List<String> candidates) {
        NpcBuildIdentity identity = context.identity();
        if (!leadsWithCriticalStrikes(context.eliteModifiers(), primaryRole, identity.frame())) {
            return null;
        }
        List<String> criticalStrikePayoffs = new ArrayList<>(candidates);
        criticalStrikePayoffs.removeIf(nodeId -> !NpcCriticalStrikeNodes.servesFocus(reach.effectiveType(nodeId), identity.focusFamilies()));
        return WeightedPick.pickOrUniform(criticalStrikePayoffs,
                nodeId -> scoring.sharpened(scoring.score(context.node(nodeId), reach.option(nodeId))), context.random());
    }

    private double payoffWeight(NpcRole primaryRole, NpcReach reach, String nodeId) {
        boolean named = namedPayoff(primaryRole, reach, nodeId);
        return scoring.score(context.node(nodeId), reach.option(nodeId)) * (named ? PAYOFF_WEIGHT : UNBIASED);
    }

    private boolean namedPayoff(NpcRole primaryRole, NpcReach reach, String nodeId) {
        SkillType option = reach.option(nodeId);
        return primaryRole.isPayoff(context.node(nodeId).getType().getId()) || option != null && primaryRole.isPayoff(option.getId());
    }

    private boolean anchorsOn(NpcReach reach, String nodeId) {
        return context.identity().anchorsOn(reach.effectiveType(nodeId));
    }

    private String highestScoringAnchor(NpcReach reach, List<String> candidates) {
        String bestNodeId = null;
        double bestScore = 0d;
        for (String nodeId : candidates) {
            if (!anchorsOn(reach, nodeId)) {
                continue;
            }
            double candidateScore = scoring.score(context.node(nodeId), reach.option(nodeId));
            if (bestNodeId == null || candidateScore > bestScore) {
                bestNodeId = nodeId;
                bestScore = candidateScore;
            }
        }
        return bestNodeId;
    }

    void countFirstGoals(int takenBefore) {
        firstGoalsTaken += takenBefore;
    }

    boolean pursueNextFirstGoal() {
        if (firstGoalsTaken >= MAX_FIRST_GOALS || !budget.canGrow()) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(budget.remaining());
        String goalNodeId = pickGoal(reach, onUnmetFloor(reach, goalCandidates(reach, budget.directionAllowance())),
                nodeId -> takenFirst(reach, nodeId) && suitsIdentityFirst(reach.effectiveType(nodeId)));
        if (goalNodeId == null) {
            return false;
        }
        if (allocator.allocateOrReject(reach, goalNodeId, NpcBuildStep.GOAL, NpcBuildStep.PATH_TO_GOAL)) {
            firstGoalsTaken++;
        }
        return true;
    }

    private boolean takenFirst(NpcReach reach, String nodeId) {
        SkillType option = reach.option(nodeId);
        return NpcNodeTags.takenFirstBy(context.node(nodeId).getType(), context.profile(), context.weaponShare())
                || NpcNodeTags.takenFirstBy(option, context.profile(), context.weaponShare());
    }

    private boolean suitsIdentityFirst(SkillType effectiveType) {
        NpcBuildIdentity identity = context.identity();
        if (identity.bandFit(effectiveType) == NpcBuildIdentity.Fit.OFF) {
            return false;
        }
        return identity.frame() != NpcBuildIdentity.Frame.PURE_CARRIER || !isRangeNode(effectiveType);
    }

    private static boolean isRangeNode(SkillType effectiveType) {
        return effectiveType != null && NpcNodeTags.of(effectiveType).getOrDefault(NpcRangeBand.LONG.npcTag(), 0f) > 0f;
    }

    boolean pursueNextGoal() {
        if (!budget.canGrow()) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(budget.remaining());
        List<String> goals = onUnmetFloor(reach, goalCandidates(reach, budget.remaining()));
        if (goals.isEmpty()) {
            return fillOne(reach);
        }
        String goalNodeId = WeightedPick.pickOrUniform(goals, nodeId -> scoring.sharpened(scoring.value(reach, nodeId)), context.random());
        allocator.allocateOrReject(reach, goalNodeId, NpcBuildStep.GOAL, NpcBuildStep.PATH_TO_GOAL);
        return true;
    }

    private String pickGoal(NpcReach reach, List<String> goalCandidates, Predicate<String> wanted) {
        List<String> candidates = new ArrayList<>(goalCandidates);
        candidates.removeIf(wanted.negate());
        return WeightedPick.pickOrUniform(candidates, nodeId -> scoring.sharpened(scoring.value(reach, nodeId)), context.random());
    }

    private List<String> onUnmetFloor(NpcReach reach, List<String> goals) {
        if (!context.identityFloorUnmet()) {
            return goals;
        }
        List<String> flooring = new ArrayList<>(goals);
        flooring.removeIf(nodeId -> !context.servesUnmetIdentityFloor(reach.effectiveType(nodeId)));
        return flooring.isEmpty() ? goals : flooring;
    }

    private List<String> goalCandidates(NpcReach reach, int allowance) {
        List<String> candidates = candidates(reach, allowance, NpcGoalTier::isGoal);
        candidates.removeIf(nodeId -> !scoring.suppliesGoal(context.node(nodeId), reach.option(nodeId)));
        return candidates;
    }

    private boolean fillOne(NpcReach reach) {
        List<String> candidates = candidates(reach, budget.remaining(), NpcGoalPursuit::isFillTier);
        candidates.removeIf(nodeId -> scoring.shuns(context.node(nodeId), reach.option(nodeId)));
        String pickedNodeId = WeightedPick.pickOrUniform(candidates, nodeId -> scoring.sharpened(scoring.value(reach, nodeId)),
                context.random());
        if (pickedNodeId == null) {
            return false;
        }
        allocator.allocateOrReject(reach, pickedNodeId, NpcBuildStep.ALLOCATED, NpcBuildStep.PATH_TO_GOAL);
        return true;
    }

    private List<String> candidates(NpcReach reach, int allowance, Predicate<SkillTier> tierWanted) {
        List<String> candidates = new ArrayList<>();
        for (String nodeId : reach.reached()) {
            if (tierWanted.test(context.node(nodeId).getType().getTier()) && !context.isRejected(nodeId)
                    && !wastedOnStation(reach, nodeId) && budget.affordable(reach, nodeId, allowance)) {
                candidates.add(nodeId);
            }
        }
        return candidates;
    }

    private static boolean isFillTier(SkillTier tier) {
        return tier == SkillTier.SMALL || tier == SkillTier.ROOT;
    }

    private boolean wastedOnStation(NpcReach reach, String nodeId) {
        SkillType effectiveType = AllocatedNode.planned(context.node(nodeId), reach.option(nodeId)).effectiveType();
        return NpcStationNodes.isWasted(effectiveType, context.profile());
    }

    List<String> integrationPriority() {
        ShipSkillData shipData = context.shipData();
        List<String> priority = new ArrayList<>();
        List<AllocatedNode> allocatedNodes = AllocatedNode.of(shipData);
        for (AllocatedNode allocated : allocatedNodes) {
            if (context.mustIntegrate(allocated.effectiveType()) && !shipData.isFleetGranted(allocated.node().getId())) {
                priority.add(allocated.node().getId());
            }
        }
        for (String requiredTypeId : context.requiredTypeIds()) {
            for (AllocatedNode allocated : allocatedNodes) {
                String nodeId = allocated.node().getId();
                if (allocated.effectiveType() != null && requiredTypeId.equals(allocated.effectiveType().getId()) && !shipData.isFleetGranted(nodeId)
                        && !priority.contains(nodeId)) {
                    priority.add(nodeId);
                }
            }
        }
        if (payoffNodeId != null && shipData.isAllocated(payoffNodeId) && !priority.contains(payoffNodeId)) {
            priority.add(payoffNodeId);
        }
        Map<String, Double> scoreByNodeId = new HashMap<>();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = context.node(nodeId);
            if (node == null || priority.contains(nodeId) || nodeId.equals(payoffNodeId) || shipData.isFleetGranted(nodeId)
                    || !NpcGoalTier.isGoal(node.getType().getTier())) {
                continue;
            }
            String optionId = shipData.getChoiceSelection(nodeId);
            scoreByNodeId.put(nodeId, scoring.score(node, optionId == null ? null : SkillTree.getType(optionId)));
        }
        List<String> ranked = new ArrayList<>(scoreByNodeId.keySet());
        ranked.sort(Comparator.comparing((String nodeId) -> -scoreByNodeId.get(nodeId)).thenComparing(Comparator.naturalOrder()));
        priority.addAll(ranked);
        return priority;
    }
}
