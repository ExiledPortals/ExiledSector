package exiledsector.skills.npc.build;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

final class NpcHullModConversion {

    private final NpcBuildContext context;
    private final NpcFit fit;
    private final NpcNodeBudget budget;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final Map<String, List<SkillNode>> equivalentsByHullMod;
    private final Set<String> pendingHullModIds;
    private final List<String> clearedForBuildaroundIds = new ArrayList<>();
    private Iterator<String> unweighedHullModIds;
    private List<Candidate> weighedCandidates;
    private boolean attemptedThisPass;
    private boolean progressedThisPass;
    private int convertedOp;

    private record Candidate(String hullModId, String nodeId, NpcReach reach) {

        int nodesTo() {
            return reach.nodesTo(nodeId);
        }
    }

    NpcHullModConversion(NpcBuildContext context, NpcFit fit, NpcNodeBudget budget, NpcPathfinder pathfinder, NpcPathAllocator allocator) {
        this.context = context;
        this.fit = fit;
        this.budget = budget;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
        this.equivalentsByHullMod = equivalentNodesByHullMod(fit.hullMods().removable());
        this.pendingHullModIds = new TreeSet<>(equivalentsByHullMod.keySet());
        pendingHullModIds.removeAll(fit.stripped());
        removeImpossibleSafetyOverrides();
        removeHullModsBlockingTheBuildaround();
    }

    private void removeImpossibleSafetyOverrides() {
        if (context.safetyOverridesPossible()) {
            return;
        }
        for (String hullModId : List.copyOf(pendingHullModIds)) {
            if (NpcSafetyOverrides.isSafetyOverridesHullMod(hullModId)) {
                removeWithoutConverting(hullModId);
            }
        }
    }

    private void removeHullModsBlockingTheBuildaround() {
        Set<String> keptHullModIds = new TreeSet<>(fit.hullMods().removable());
        keptHullModIds.removeAll(fit.stripped());
        for (String hullModId : keptHullModIds) {
            if (blocksAnyOf(hullModId, context.buildaroundNeeds().requiredTypeIds())) {
                fit.strip(hullModId);
                pendingHullModIds.remove(hullModId);
                clearedForBuildaroundIds.add(hullModId);
            }
        }
    }

    void settleClearedHullMods() {
        Set<String> heldTypeIds = AllocatedNode.of(context.shipData()).stream().map(AllocatedNode::skillTypeId).collect(Collectors.toSet());
        List<String> heldRequiredTypeIds = context.buildaroundNeeds().requiredTypeIds().stream().filter(heldTypeIds::contains).toList();
        for (String hullModId : clearedForBuildaroundIds) {
            if (blocksAnyOf(hullModId, heldRequiredTypeIds)) {
                convertedOp += fit.opCost(hullModId);
                logRemoval(hullModId);
            } else {
                fit.restore(hullModId);
            }
        }
        if (!clearedForBuildaroundIds.isEmpty()) {
            budget.settle(convertedOp);
        }
    }

    private boolean blocksAnyOf(String hullModId, List<String> requiredTypeIds) {
        NpcBuildaroundNeeds needs = context.buildaroundNeeds();
        List<SkillNode> equivalentNodes = equivalentsByHullMod.getOrDefault(hullModId, List.of());
        boolean blocks = false;
        for (String requiredTypeId : requiredTypeIds) {
            SkillType requiredType = SkillTree.getType(requiredTypeId);
            blocks |= requiredType != null && requiredType.getExclusiveAndOwnHullModIds().contains(hullModId);
            for (SkillNode node : equivalentNodes) {
                String equivalentTypeId = node.getType().getId();
                if (equivalentTypeId.equals(requiredTypeId) || needs.alternativesTo(requiredTypeId).contains(equivalentTypeId)) {
                    return false;
                }
                blocks |= requiredType != null && requiredType.isExclusiveWith(node.getType());
            }
        }
        return blocks;
    }

    private void removeWithoutConverting(String hullModId) {
        convertedOp += fit.opCost(hullModId);
        fit.strip(hullModId);
        pendingHullModIds.remove(hullModId);
        logRemoval(hullModId);
    }

    private void logRemoval(String hullModId) {
        List<SkillNode> equivalentNodes = equivalentsByHullMod.getOrDefault(hullModId, List.of());
        String loggedNodeId = equivalentNodes.isEmpty() ? context.rootId() : equivalentNodes.get(0).getId();
        context.log(loggedNodeId, NpcBuildStep.HULLMOD_REMOVED + hullModId);
    }

    private Map<String, List<SkillNode>> equivalentNodesByHullMod(Set<String> removableHullModIds) {
        Map<String, List<SkillNode>> nodesByHullMod = new TreeMap<>();
        for (SkillNode node : context.topology().sortedById()) {
            String hullModId = node.getType().getEquivalentHullModId();
            SkillTier tier = node.getType().getTier();
            if (hullModId != null && removableHullModIds.contains(hullModId) && !tier.isWormhole() && tier != SkillTier.ROOT) {
                nodesByHullMod.computeIfAbsent(hullModId, key -> new ArrayList<>()).add(node);
            }
        }
        return nodesByHullMod;
    }

    boolean step() {
        if (unweighedHullModIds == null && weighedCandidates == null) {
            if (pendingHullModIds.isEmpty()) {
                return false;
            }
            unweighedHullModIds = new ArrayList<>(pendingHullModIds).iterator();
            weighedCandidates = new ArrayList<>();
            attemptedThisPass = false;
            progressedThisPass = false;
        }
        if (unweighedHullModIds != null) {
            if (unweighedHullModIds.hasNext()) {
                Candidate candidate = weigh(unweighedHullModIds.next());
                if (candidate != null) {
                    weighedCandidates.add(candidate);
                }
                return true;
            }
            unweighedHullModIds = null;
            weighedCandidates.sort(Comparator.comparingInt(Candidate::nodesTo));
        }
        if (!weighedCandidates.isEmpty()) {
            convert(weighedCandidates.remove(0));
            return true;
        }
        weighedCandidates = null;
        return progressedThisPass && !pendingHullModIds.isEmpty();
    }

    private Candidate weigh(String hullModId) {
        int allowance = budget.allowanceWith(convertedOp + fit.opCost(hullModId));
        if (allowance <= 0) {
            return null;
        }
        Set<String> fitInstalled = fit.currentInstalled();
        fitInstalled.remove(hullModId);
        NpcReach reach = pathfinder.search(fitInstalled, allowance);
        String bestNodeId = null;
        for (SkillNode node : equivalentsByHullMod.get(hullModId)) {
            String nodeId = node.getId();
            if (reach.reaches(nodeId) && !context.isRejected(nodeId) && budget.affordable(reach, nodeId, allowance)
                    && (bestNodeId == null || reach.nodesTo(nodeId) < reach.nodesTo(bestNodeId))) {
                bestNodeId = nodeId;
            }
        }
        return bestNodeId == null ? null : new Candidate(hullModId, bestNodeId, reach);
    }

    private void convert(Candidate weighed) {
        Candidate candidate = attemptedThisPass ? weigh(weighed.hullModId()) : weighed;
        if (candidate == null) {
            return;
        }
        String hullModId = candidate.hullModId();
        attemptedThisPass = true;
        progressedThisPass = true;
        if (allocator.allocateOrReject(candidate.reach(), candidate.nodeId(), NpcBuildStep.CONVERTED_HULLMOD + hullModId,
                NpcBuildStep.PATH_TO_CONVERTED_HULLMOD + hullModId)) {
            convertedOp += fit.opCost(hullModId);
            fit.strip(hullModId);
            pendingHullModIds.remove(hullModId);
        }
    }

    void settleBudget() {
        for (String hullModId : pendingHullModIds) {
            context.log(equivalentsByHullMod.get(hullModId).get(0).getId(), NpcBuildStep.HULLMOD_KEPT + hullModId);
        }
        budget.settle(convertedOp);
    }
}
