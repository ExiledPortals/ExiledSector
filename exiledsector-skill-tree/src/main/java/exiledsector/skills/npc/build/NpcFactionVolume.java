package exiledsector.skills.npc.build;

import exiledsector.skills.AnchorLinks;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.npc.scoring.NpcGoalTier;
import exiledsector.skills.tags.SkillTags;

final class NpcFactionVolume {

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final String volume;
    private final String anchorItemId;
    private String exitId;
    private String anchorSocketId;
    private int nodesTaken;

    NpcFactionVolume(NpcBuildContext context, NpcNodeBudget budget, NpcBuildRequest request) {
        this.context = context;
        this.budget = budget;
        this.volume = request.factionVolume() != null && SkillTags.FACTION_VOLUMES.contains(request.factionVolume())
                ? request.factionVolume() : null;
        this.anchorItemId = request.factionAnchorItemId();
        this.exitId = openableExit();
    }

    private String openableExit() {
        String anchorExitId = volume == null || anchorItemId == null ? null : AnchorLinks.lookup().exitNodeId(anchorItemId);
        SkillNode exit = anchorExitId == null ? null : context.node(anchorExitId);
        boolean openable = exit != null && exit.getType().getTier() == SkillTier.WORMHOLE_EXIT && volume.equals(exit.getVolume())
                && !context.isLockedWormhole(exit.getType());
        return openable ? anchorExitId : null;
    }

    boolean isOpen() {
        return exitId != null;
    }

    boolean contains(SkillNode node) {
        return volume != null && volume.equals(node.getVolume());
    }

    boolean allows(String nodeVolume) {
        return nodeVolume == null || SkillTags.CORE_VOLUME.equals(nodeVolume) || nodeVolume.equals(volume);
    }

    int nodesTaken() {
        return nodesTaken;
    }

    void recordTaken(SkillNode node) {
        if (contains(node)) {
            nodesTaken++;
        }
    }

    boolean takesGoal() {
        ShipSkillData shipData = context.shipData();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = context.node(nodeId);
            if (node != null && !shipData.isFleetGranted(nodeId) && contains(node) && NpcGoalTier.isGoal(node.getType().getTier())) {
                return true;
            }
        }
        return false;
    }

    String exitThrough(SkillNode socket) {
        ShipSkillData shipData = context.shipData();
        boolean canTakeAnchor = exitId != null && socket.getType().getTier() == SkillTier.STABLE_LOCATION && anchorSocketId == null
                && shipData.getSocketedItem(socket.getId()) == null && !shipData.isAllocated(exitId);
        return canTakeAnchor ? exitId : null;
    }

    void anchorAllocatedSocket() {
        if (exitId == null || anchorSocketId != null || budget.slotsLeft() <= 0 || budget.remaining() <= 0) {
            return;
        }
        String socketId = emptyAllocatedSocket();
        if (socketId != null && socketAnchor(socketId)) {
            context.log(exitId, NpcBuildStep.WORMHOLE_EXIT);
        }
    }

    private String emptyAllocatedSocket() {
        ShipSkillData shipData = context.shipData();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = context.node(nodeId);
            if (node != null && node.getType().getTier() == SkillTier.STABLE_LOCATION && shipData.getSocketedItem(nodeId) == null) {
                return nodeId;
            }
        }
        return null;
    }

    boolean socketAnchor(String socketId) {
        ShipSkillData shipData = context.shipData();
        shipData.socketItem(socketId, anchorItemId);
        if (exitId.equals(ShipTreeLinks.anchorExit(shipData, socketId))) {
            anchorSocketId = socketId;
            ShipTrees.openAnchorWormholes(shipData, budget.maxNodes() + 1);
            if (shipData.isAllocated(exitId)) {
                return true;
            }
        }
        releaseAnchor(socketId);
        return false;
    }

    void releaseSocketedAnchor() {
        if (anchorSocketId != null) {
            releaseAnchor(anchorSocketId);
        }
    }

    private void releaseAnchor(String socketId) {
        ShipSkillData shipData = context.shipData();
        shipData.unsocketItem(socketId);
        SkillNode exit = context.node(exitId);
        if (exit != null && shipData.isAllocated(exitId)) {
            ShipTrees.deallocate(shipData, exit);
        }
        anchorSocketId = null;
    }

    boolean closeIfUnused() {
        if (exitId == null || allocatesVolumeNode()) {
            return false;
        }
        boolean released = anchorSocketId != null;
        if (released) {
            context.steps().removeIf(step -> step.nodeId().equals(exitId) && NpcBuildStep.WORMHOLE_EXIT.equals(step.outcome()));
            context.log(exitId, NpcBuildStep.ANCHOR_REMOVED);
            releaseAnchor(anchorSocketId);
        }
        exitId = null;
        return released;
    }

    private boolean allocatesVolumeNode() {
        ShipSkillData shipData = context.shipData();
        for (String nodeId : shipData.getAllocatedNodeIds()) {
            SkillNode node = context.node(nodeId);
            if (node != null && !shipData.isFleetGranted(nodeId) && contains(node) && node.getType().getTier() != SkillTier.WORMHOLE_EXIT) {
                return true;
            }
        }
        return false;
    }
}
