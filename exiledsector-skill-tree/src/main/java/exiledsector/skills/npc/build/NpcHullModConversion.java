package exiledsector.skills.npc.build;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

final class NpcHullModConversion {

    private final NpcBuildContext context;
    private final NpcFit fit;
    private final NpcNodeBudget budget;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final Map<String, List<SkillNode>> equivalentsByHullMod;
    private final Set<String> pendingHullModIds;
    private Iterator<String> unweighedHullModIds;
    private int convertedOp;
    private String bestHullModId;
    private String bestNodeId;
    private NpcReach bestReach;

    NpcHullModConversion(NpcBuildContext context, NpcFit fit, NpcNodeBudget budget, NpcPathfinder pathfinder, NpcPathAllocator allocator) {
        this.context = context;
        this.fit = fit;
        this.budget = budget;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
        this.equivalentsByHullMod = equivalentNodesByHullMod(fit.hullMods().removable());
        this.pendingHullModIds = new TreeSet<>(equivalentsByHullMod.keySet());
        pendingHullModIds.removeAll(fit.stripped());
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
        if (unweighedHullModIds == null) {
            if (pendingHullModIds.isEmpty()) {
                return false;
            }
            unweighedHullModIds = new ArrayList<>(pendingHullModIds).iterator();
        }
        if (unweighedHullModIds.hasNext()) {
            weigh(unweighedHullModIds.next());
            return true;
        }
        unweighedHullModIds = null;
        return convertBest();
    }

    private void weigh(String hullModId) {
        Set<String> fitInstalled = fit.currentInstalled();
        fitInstalled.remove(hullModId);
        NpcReach reach = pathfinder.search(fitInstalled);
        int allowance = budget.allowanceWith(convertedOp + fit.opCost(hullModId));
        for (SkillNode node : equivalentsByHullMod.get(hullModId)) {
            String nodeId = node.getId();
            if (reach.reaches(nodeId) && !context.isRejected(nodeId) && budget.affordable(reach, nodeId, allowance)
                    && (bestNodeId == null || reach.nodesTo(nodeId) < bestReach.nodesTo(bestNodeId))) {
                bestHullModId = hullModId;
                bestNodeId = nodeId;
                bestReach = reach;
            }
        }
    }

    private boolean convertBest() {
        if (bestHullModId == null) {
            return false;
        }
        String hullModId = bestHullModId;
        String nodeId = bestNodeId;
        NpcReach reach = bestReach;
        bestHullModId = null;
        bestNodeId = null;
        bestReach = null;
        if (allocator.allocateOrReject(reach, nodeId, NpcBuildStep.CONVERTED_HULLMOD + hullModId,
                NpcBuildStep.PATH_TO_CONVERTED_HULLMOD + hullModId)) {
            convertedOp += fit.opCost(hullModId);
            fit.strip(hullModId);
            pendingHullModIds.remove(hullModId);
        }
        return true;
    }

    void settleBudget() {
        for (String hullModId : pendingHullModIds) {
            context.log(equivalentsByHullMod.get(hullModId).get(0).getId(), NpcBuildStep.HULLMOD_KEPT + hullModId);
        }
        budget.settle(convertedOp);
    }
}
