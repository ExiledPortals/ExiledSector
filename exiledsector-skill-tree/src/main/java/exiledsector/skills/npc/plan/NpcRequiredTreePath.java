package exiledsector.skills.npc.plan;

import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.TreeSearch;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.faction.NpcTechLevel;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcRequiredTreePath {

    static final int UNREACHABLE = Integer.MAX_VALUE;
    private static final NpcTreeCache<Integer> NODES_NEEDED = new NpcTreeCache<>();

    private final SkillTreeTopology topology = SkillTree.topology();
    private final Set<String> heldNodeIds = new HashSet<>();
    private final Set<String> openVolumes = new HashSet<>();
    private final Set<String> socketedLocationIds = new HashSet<>();
    private final Map<String, Integer> copiesWantedByTypeId = new HashMap<>();
    private int nodesTaken;

    private NpcRequiredTreePath(NpcTechLevel rootTech) {
        NpcTreeRoots.startingChoices(rootTech).forEach(root -> heldNodeIds.add(root.getId()));
    }

    public static int nodesNeeded(List<String> typeIds, NpcTechLevel rootTech) {
        List<String> reachableCounts = typeIds.stream().map(typeId -> String.valueOf(NpcReachableNodes.of(typeId).size())).toList();
        String key = String.join(",", typeIds) + "|" + rootTech + "|" + String.join(",", reachableCounts);
        return NODES_NEEDED.valueOf(key, () -> {
            NpcRequiredTreePath path = new NpcRequiredTreePath(rootTech);
            return typeIds.stream().allMatch(path::take) ? path.nodesTaken : UNREACHABLE;
        });
    }

    static String firstUnreachable(List<String> typeIds, NpcTechLevel rootTech) {
        NpcRequiredTreePath path = new NpcRequiredTreePath(rootTech);
        return typeIds.stream().filter(typeId -> !path.take(typeId)).findFirst().orElse(null);
    }

    private boolean take(String typeId) {
        List<SkillNode> targets = NpcReachableNodes.of(typeId);
        int copiesWanted = copiesWantedByTypeId.merge(typeId, 1, Integer::sum);
        if (targets.stream().filter(target -> heldNodeIds.contains(target.getId())).count() >= copiesWanted) {
            return true;
        }
        if (!targets.isEmpty() && targets.stream().noneMatch(NpcReachableNodes::inCoreVolume)
                && !openVolume(targets.get(targets.size() - 1).getVolume())) {
            return false;
        }
        return takeNearest(targets);
    }

    private boolean openVolume(String volume) {
        if (openVolumes.contains(volume)) {
            return true;
        }
        String exitId = WormholeAnchorDefinitions.exitNodeId(WormholeAnchorDefinitions.definitionIdFor(volume));
        String stableLocationId = emptyStableLocationId();
        if (exitId == null || stableLocationId == null) {
            return false;
        }
        socketedLocationIds.add(stableLocationId);
        openVolumes.add(volume);
        heldNodeIds.add(exitId);
        return true;
    }

    private String emptyStableLocationId() {
        List<SkillNode> emptyLocations = topology.sortedById().stream()
                .filter(node -> node.getType().getTier() == SkillTier.STABLE_LOCATION && !socketedLocationIds.contains(node.getId())).toList();
        if (emptyLocations.stream().noneMatch(node -> heldNodeIds.contains(node.getId())) && !takeNearest(emptyLocations)) {
            return null;
        }
        return emptyLocations.stream().map(SkillNode::getId).filter(heldNodeIds::contains).findFirst().orElse(null);
    }

    private boolean takeNearest(Collection<SkillNode> targets) {
        TreeSearch search = TreeSearch.from(topology, heldNodeIds, this::canCross);
        String nearestId = null;
        for (SkillNode target : targets) {
            String targetId = target.getId();
            if (!heldNodeIds.contains(targetId) && search.reaches(targetId)
                    && (nearestId == null || search.distance(targetId) < search.distance(nearestId))) {
                nearestId = targetId;
            }
        }
        if (nearestId == null) {
            return false;
        }
        nodesTaken += search.distance(nearestId);
        for (String nodeId = nearestId; !search.isSeed(nodeId); nodeId = search.parent(nodeId)) {
            heldNodeIds.add(nodeId);
        }
        return true;
    }

    private boolean canCross(SkillNode node) {
        return !node.getType().getTier().isWormhole() && (NpcReachableNodes.inCoreVolume(node) || openVolumes.contains(node.getVolume()));
    }
}
