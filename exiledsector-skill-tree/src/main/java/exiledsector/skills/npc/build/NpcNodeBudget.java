package exiledsector.skills.npc.build;

import exiledsector.skills.ShipTrees;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.ship.NpcFreedOp;

final class NpcNodeBudget {

    static final float DIRECTION_SHARE = 2f / 3f;

    private final NpcBuildContext context;
    private final int freeNodeCount;
    private final int maxNodes;
    private final int opCostPerNode;
    private int nodeBudget;
    private boolean settled;
    private int nodesSpent;

    NpcNodeBudget(NpcBuildContext context, int freeNodeCount, NpcFreedOp freedOp) {
        this.context = context;
        this.freeNodeCount = freeNodeCount;
        this.maxNodes = Math.min(freedOp.maxNodeCount(), NpcSkillTreeBuilder.MAX_NODE_COUNT);
        this.opCostPerNode = freedOp.opCostPerNode();
        this.nodeBudget = Math.min(freeNodeCount, maxNodes);
    }

    int maxNodes() {
        return maxNodes;
    }

    int total() {
        return nodeBudget;
    }

    int remaining() {
        return nodeBudget - nodesSpent;
    }

    int slotsLeft() {
        return maxNodes - (ShipTrees.usedNodeSlots(context.shipData()) - 1);
    }

    boolean canGrow() {
        return remaining() > 0 && slotsLeft() > 0;
    }

    int directionAllowance() {
        return (int) Math.ceil(remaining() * DIRECTION_SHARE);
    }

    float directionNodes() {
        return nodeBudget * DIRECTION_SHARE;
    }

    boolean affordable(NpcReach reach, String nodeId, int allowance) {
        return reach.nodesTo(nodeId) <= allowance && reach.newNodesTo(nodeId) <= slotsLeft();
    }

    int allowanceWith(int convertedOp) {
        return Math.min(freeNodeCount + convertedOp / opCostPerNode, maxNodes) - nodesSpent;
    }

    void settle(int convertedOp) {
        nodeBudget = Math.min(freeNodeCount + convertedOp / opCostPerNode, maxNodes);
        settled = true;
        passHalfwayIfReached();
    }

    void spend() {
        nodesSpent++;
    }

    void refund() {
        nodesSpent--;
    }

    boolean spentPastFreeNodes() {
        return nodesSpent > freeNodeCount;
    }

    void passHalfwayIfReached() {
        NpcMomentum momentum = context.momentum();
        if (settled && !momentum.isPastHalfway() && nodeBudget > 0 && nodesSpent * 2 >= nodeBudget) {
            momentum.passHalfway();
        }
    }
}
