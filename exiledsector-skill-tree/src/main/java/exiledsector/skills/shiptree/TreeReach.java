package exiledsector.skills.shiptree;

import exiledsector.items.subroutine.RadiusUniques;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.TreeSearch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TreeReach {

    private TreeReach() {
    }

    public static Set<String> reachableAllocatedNodeIds(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId) {
        return reachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
    }

    public static Set<String> reachableAllocatedNodeIds(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Set<String> excludedNodeIds) {
        Set<String> reached = pathReachableAllocatedNodeIds(data, topology, satisfiedRootId, excludedNodeIds);
        reached.addAll(grantedReachableNodeIds(data, topology, reached, excludedNodeIds));
        return reached;
    }

    public static Set<String> pathReachableAllocatedNodeIds(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId) {
        return pathReachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
    }

    public static Set<String> grantOnlyNodeIds(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId) {
        if (ShipTreeLinks.grantedNodesBySocket(data).isEmpty() && (data.fleetGrantNodeIds == null || data.fleetGrantNodeIds.isEmpty())) {
            return Set.of();
        }
        Set<String> pathReached = pathReachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
        Set<String> grantOnly = new LinkedHashSet<>(grantedReachableNodeIds(data, topology, pathReached, Set.of()));
        grantOnly.removeAll(pathReached);
        return grantOnly;
    }

    public static boolean canDeallocate(ShipSkillData data, SkillNode node, SkillTreeTopology topology, String satisfiedRootId) {
        Set<String> excluded = new HashSet<>();
        excluded.add(node.getId());
        String pairedId = ShipTreeLinks.wormholePartner(data, node);
        if (pairedId != null) excluded.add(pairedId);

        Set<String> reachableBefore = reachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of());
        Set<String> reachableAfter = reachableAllocatedNodeIds(data, topology, satisfiedRootId, excluded);
        Set<String> closingRelease = closingRelease(data, node, topology, satisfiedRootId, reachableBefore);
        List<String> grantedNodeIds = ShipTreeLinks.grantedNodesBySocket(data).getOrDefault(node.getId(), List.of());

        for (String allocatedId : reachableBefore) {
            if (excluded.contains(allocatedId) || closingRelease.contains(allocatedId) || grantedNodeIds.contains(allocatedId)) continue;
            if (!reachableAfter.contains(allocatedId)) {
                return false;
            }
        }
        return true;
    }

    private static Set<String> closingRelease(ShipSkillData data, SkillNode node, SkillTreeTopology topology, String satisfiedRootId, Set<String> reachableBefore) {
        String exitId = ShipTreeLinks.anchorExit(data, node.getId());
        if (exitId == null && ShipTreeLinks.anchorSocket(data, node.getId()) != null) {
            exitId = node.getId();
        }
        if (exitId == null) {
            return Set.of();
        }
        Set<String> released = new HashSet<>(reachableBefore);
        released.removeAll(reachableAllocatedNodeIds(data, topology, satisfiedRootId, Set.of(exitId)));
        return released;
    }

    private static List<String> grantedReachableNodeIds(ShipSkillData data, SkillTreeTopology topology, Set<String> pathReached, Set<String> excludedNodeIds) {
        List<String> granted = new ArrayList<>();
        for (Map.Entry<String, List<String>> grantLink : ShipTreeLinks.grantedNodesBySocket(data).entrySet()) {
            if (!pathReached.contains(grantLink.getKey())) {
                continue;
            }
            for (String grantedNodeId : grantLink.getValue()) {
                if (data.isAllocated(grantedNodeId) && !excludedNodeIds.contains(grantedNodeId) && topology.node(grantedNodeId) != null) {
                    granted.add(grantedNodeId);
                }
            }
        }
        if (data.fleetGrantNodeIds != null) {
            for (String fleetGrantedId : data.fleetGrantNodeIds) {
                if (data.isAllocated(fleetGrantedId) && !excludedNodeIds.contains(fleetGrantedId) && topology.node(fleetGrantedId) != null) {
                    granted.add(fleetGrantedId);
                }
            }
        }
        return granted;
    }

    private static Set<String> pathReachableAllocatedNodeIds(ShipSkillData data, SkillTreeTopology topology, String satisfiedRootId, Set<String> excludedNodeIds) {
        List<String> seeds = new ArrayList<>();
        if (satisfiedRootId != null && !excludedNodeIds.contains(satisfiedRootId)) {
            seeds.add(satisfiedRootId);
        }
        for (String allocatedId : data.allocatedNodeIds) {
            SkillNode allocatedNode = excludedNodeIds.contains(allocatedId) ? null : topology.node(allocatedId);
            if (allocatedNode != null && allocatedNode.getConnectedNodeIds().isEmpty()) {
                seeds.add(allocatedId);
            }
        }
        Set<String> reached = allocatedReach(data, topology, seeds, excludedNodeIds);
        Map<String, Set<String>> freeEntryBySocket = RadiusUniques.of(data).freeEntryNodeIdsBySocketId();
        Set<String> openedSocketIds = new HashSet<>();
        boolean opened = true;
        while (opened) {
            opened = false;
            for (Map.Entry<String, Set<String>> freeEntry : freeEntryBySocket.entrySet()) {
                if (reached.contains(freeEntry.getKey()) && openedSocketIds.add(freeEntry.getKey())) {
                    freeEntry.getValue().stream().filter(nodeId -> data.isAllocated(nodeId) && !excludedNodeIds.contains(nodeId)
                            && topology.node(nodeId) != null).forEach(seeds::add);
                    opened = true;
                }
            }
            if (opened) {
                reached = allocatedReach(data, topology, seeds, excludedNodeIds);
            }
        }
        return reached;
    }

    private static Set<String> allocatedReach(ShipSkillData data, SkillTreeTopology topology, List<String> seeds, Set<String> excludedNodeIds) {
        return new HashSet<>(TreeSearch.from(topology, seeds,
                child -> !excludedNodeIds.contains(child.getId()) && data.isAllocated(child.getId())
                        && child.getType().getTier() != SkillTier.WORMHOLE_EXIT,
                child -> allocatedWormholePartner(data, child, excludedNodeIds)).reached());
    }

    private static String allocatedWormholePartner(ShipSkillData data, SkillNode node, Set<String> excludedNodeIds) {
        String partnerId = ShipTreeLinks.wormholePartner(data, node);
        return partnerId != null && !excludedNodeIds.contains(partnerId) && data.isAllocated(partnerId) ? partnerId : null;
    }
}
