package exiledsector.skills.npc.build;

import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.drop.NpcItems;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;

import java.util.List;
import java.util.function.Predicate;

final class NpcBuildaroundNodes {

    static final long NPC_ANCHOR_SEED = 0L;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final NpcBuildaroundNeeds needs;
    private final List<String> requiredTypeIds;
    private final List<String> optionalTypeIds;
    private int nextIndex;
    private int nextOptionalIndex;
    private int taken;
    private boolean missed;

    NpcBuildaroundNodes(NpcBuildContext context, NpcNodeBudget budget, NpcPathfinder pathfinder, NpcPathAllocator allocator,
                        NpcBuildaroundNeeds needs) {
        this.context = context;
        this.budget = budget;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
        this.needs = needs;
        this.requiredTypeIds = needs.requiredTypeIds();
        this.optionalTypeIds = needs.optionalTypeIds();
    }

    boolean takeNext() {
        if (nextIndex < requiredTypeIds.size()) {
            String typeId = requiredTypeIds.get(nextIndex);
            int copiesNeeded = (int) requiredTypeIds.subList(0, ++nextIndex).stream().filter(typeId::equals).count();
            if (heldCount(typeId) >= copiesNeeded || take(typeId)) {
                taken++;
            } else {
                missed = true;
                context.log(context.rootId(), NpcBuildStep.BUILDAROUND_MISSED + typeId);
            }
            return true;
        }
        if (missed || nextOptionalIndex >= optionalTypeIds.size()) {
            return false;
        }
        String typeId = optionalTypeIds.get(nextOptionalIndex);
        int copiesNeeded = (int) (requiredTypeIds.stream().filter(typeId::equals).count()
                + optionalTypeIds.subList(0, ++nextOptionalIndex).stream().filter(typeId::equals).count());
        if (heldCount(typeId) >= copiesNeeded || take(typeId)) {
            taken++;
        } else {
            context.log(context.rootId(), NpcBuildStep.OPTIONAL_BUILDAROUND_MISSED + typeId);
        }
        return true;
    }

    int taken() {
        return taken;
    }

    private boolean take(String typeId) {
        boolean raisesLogisticsCap = LogisticsNodes.isLogistics(SkillTree.getType(typeId)) && context.logisticsCapFull();
        if (raisesLogisticsCap) {
            context.raiseLogisticsCap();
        }
        boolean taken = reachAndAllocate(typeId);
        if (raisesLogisticsCap && !taken) {
            context.lowerLogisticsCap();
        }
        return taken;
    }

    private boolean reachAndAllocate(String typeId) {
        String volume = volumeOf(typeId);
        if (volume != null && !openVolume(volume)) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(budget.remaining());
        String targetId = nearest(reach, node -> node.getType().getId().equals(typeId));
        return targetId != null && allocator.allocateOrReject(reach, targetId, NpcBuildStep.BUILDAROUND, NpcBuildStep.PATH_TO_BUILDAROUND);
    }

    private String volumeOf(String typeId) {
        String volume = null;
        for (SkillNode node : context.topology().sortedById()) {
            if (node.getType().getId().equals(typeId)) {
                if (NpcPathfinder.inCoreVolume(node)) {
                    return null;
                }
                volume = node.getVolume();
            }
        }
        return volume;
    }

    private boolean openVolume(String volume) {
        if (context.opensVolume(volume)) {
            return true;
        }
        String definitionId = WormholeAnchorDefinitions.definitionIdFor(volume);
        String exitId = definitionId == null ? null : WormholeAnchorDefinitions.exitNodeId(definitionId);
        if (exitId == null || context.node(exitId) == null) {
            return false;
        }
        ShipSkillData shipData = context.shipData();
        String socketId = emptyStableLocation();
        if (socketId == null) {
            NpcReach reach = pathfinder.searchCurrentFit(budget.remaining());
            String stableLocationId = nearest(reach, node -> node.getType().getTier() == SkillTier.STABLE_LOCATION);
            if (stableLocationId == null || !allocator.allocateOrReject(reach, stableLocationId, NpcBuildStep.PATH_TO_BUILDAROUND,
                    NpcBuildStep.PATH_TO_BUILDAROUND)) {
                return false;
            }
            socketId = stableLocationId;
        }
        shipData.socketItem(socketId, NpcItems.id(definitionId, NPC_ANCHOR_SEED));
        ShipTrees.openAnchorWormholes(shipData, Integer.MAX_VALUE);
        if (!shipData.isAllocated(exitId)) {
            shipData.unsocketItem(socketId);
            return false;
        }
        context.log(socketId, NpcBuildStep.ANCHOR_SOCKETED + definitionId);
        context.log(exitId, NpcBuildStep.WORMHOLE_EXIT);
        context.openVolume(volume);
        return true;
    }

    private String emptyStableLocation() {
        ShipSkillData shipData = context.shipData();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = context.node(nodeId);
            if (node != null && node.getType().getTier() == SkillTier.STABLE_LOCATION && shipData.getSocketedItem(nodeId) == null) {
                return nodeId;
            }
        }
        return null;
    }

    private String nearest(NpcReach reach, Predicate<SkillNode> wanted) {
        String nearestId = null;
        for (String nodeId : reach.reached()) {
            if (wanted.test(context.node(nodeId)) && !context.isRejected(nodeId)
                    && (nearestId == null || reach.nodesTo(nodeId) < reach.nodesTo(nearestId))) {
                nearestId = nodeId;
            }
        }
        return nearestId;
    }

    private int heldCount(String typeId) {
        int count = allocatedCount(typeId);
        for (String alternativeTypeId : needs.alternativesTo(typeId)) {
            count += allocatedCount(alternativeTypeId);
        }
        return count;
    }

    private int allocatedCount(String typeId) {
        int count = 0;
        for (AllocatedNode allocated : AllocatedNode.of(context.shipData())) {
            if (allocated.node().getType().getId().equals(typeId) || allocated.effectiveType().getId().equals(typeId)) {
                count++;
            }
        }
        return count;
    }
}
