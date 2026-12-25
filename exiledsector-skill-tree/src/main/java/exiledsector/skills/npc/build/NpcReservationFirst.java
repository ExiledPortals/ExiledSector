package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.data.WeightedPick;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.SkillNode;
import exiledsector.skills.npc.elite.NpcAuraReservation;
import exiledsector.skills.npc.level.NpcBuildQuality;

import java.util.ArrayList;
import java.util.List;

final class NpcReservationFirst {

    static final float MAX_BUDGET_SHARE = 0.5f;

    private final NpcBuildContext context;
    private final NpcNodeBudget budget;
    private final NpcPathfinder pathfinder;
    private final NpcPathAllocator allocator;
    private final NpcBuildQuality quality;
    private int nodesSpent;

    NpcReservationFirst(NpcBuildContext context, NpcNodeBudget budget, NpcPathfinder pathfinder, NpcPathAllocator allocator, NpcBuildQuality quality) {
        this.context = context;
        this.budget = budget;
        this.pathfinder = pathfinder;
        this.allocator = allocator;
        this.quality = quality;
    }

    boolean takeNext() {
        if (!context.eliteModifiers().auraShip() || !budget.canGrow() || !NpcAuraReservation.overThreshold(context.reservedPercent(null))) {
            return false;
        }
        int allowance = Math.min(budget.remaining(), (int) Math.floor(budget.total() * MAX_BUDGET_SHARE) - nodesSpent);
        if (allowance <= 0) {
            return false;
        }
        NpcReach reach = pathfinder.searchCurrentFit(allowance);
        HullSize hullSize = context.profile().hullSize();
        List<String> candidates = new ArrayList<>();
        for (String nodeId : reach.reached()) {
            if (!context.isRejected(nodeId) && budget.affordable(reach, nodeId, allowance) && efficiencyOf(reach, nodeId, hullSize) > 0f) {
                candidates.add(nodeId);
            }
        }
        String pickedNodeId = WeightedPick.pickOrUniform(candidates,
                nodeId -> quality.sharpened(efficiencyOf(reach, nodeId, hullSize) / Math.max(1, reach.newNodesTo(nodeId))), context.random());
        if (pickedNodeId == null) {
            return false;
        }
        int remainingBefore = budget.remaining();
        allocator.allocateOrReject(reach, pickedNodeId, NpcBuildStep.FLUX_RESERVATION, NpcBuildStep.PATH_TO_FLUX_RESERVATION);
        nodesSpent += remainingBefore - budget.remaining();
        return true;
    }

    private float efficiencyOf(NpcReach reach, String nodeId, HullSize hullSize) {
        SkillNode node = context.node(nodeId);
        return NpcAuraReservation.reservationEfficiency(AllocatedNode.planned(node, reach.option(nodeId)).effectiveType(), hullSize);
    }
}
