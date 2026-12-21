package exiledsector.skills.npc.plan;

import exiledsector.Seeds;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NpcPlanSlotAssignment {

    public static final float COMPLEMENT_WEIGHT = 0.25f;
    private static final float DP_TOLERANCE = 0.0001f;

    public record Ship(String id, NpcPlanHull hull, float deploymentPoints) {
    }

    public record Placement(String shipId, String slotId, float score) {

        public boolean fits() {
            return score > 0f;
        }
    }

    public record SlotBounds(float min, float max) {
    }

    private record Candidate(Ship ship, int order) {
    }

    private final NpcBuildPlan plan;
    private final Map<String, SlotBounds> dpBoundsBySlot = new LinkedHashMap<>();
    private final Map<String, Float> filledDpBySlot = new HashMap<>();
    private final Map<String, Placement> placementsByShip = new HashMap<>();

    private NpcPlanSlotAssignment(NpcBuildPlan plan, float fleetDp) {
        this.plan = plan;
        boundsOf(plan).forEach((slotId, bounds) -> {
            dpBoundsBySlot.put(slotId, new SlotBounds(bounds.min() * fleetDp, bounds.max() * fleetDp));
            filledDpBySlot.put(slotId, 0f);
        });
    }

    public static float score(NpcPlanSlot slot, NpcPlanHull hull) {
        if (!slot.admits(hull)) {
            return 0f;
        }
        float complementShare = 0f;
        for (NpcWeaponFamily group : slot.complementGroups()) {
            complementShare += hull.mountShare(group);
        }
        return hull.mountShare(slot.mainGroup()) + COMPLEMENT_WEIGHT * Math.min(1f, complementShare);
    }

    public static Map<String, SlotBounds> boundsOf(NpcBuildPlan plan) {
        float fixedMin = 0f;
        float fixedMax = 0f;
        for (NpcPlanSlot slot : plan.slots()) {
            if (!slot.share().rest()) {
                fixedMin += slot.share().min();
                fixedMax += slot.share().max();
            }
        }
        Map<String, SlotBounds> boundsBySlot = new LinkedHashMap<>();
        for (NpcPlanSlot slot : plan.slots()) {
            NpcPlanShare share = slot.share();
            boundsBySlot.put(slot.id(), share.rest() ? new SlotBounds(Math.max(0f, 1f - fixedMax), Math.max(0f, 1f - fixedMin))
                    : new SlotBounds(share.min(), share.max()));
        }
        return boundsBySlot;
    }

    public static List<Placement> assign(NpcBuildPlan plan, List<Ship> ships, long seed) {
        if (plan.slots().isEmpty()) {
            return List.of();
        }
        float fleetDp = 0f;
        for (Ship ship : ships) {
            fleetDp += ship.deploymentPoints();
        }
        NpcPlanSlotAssignment assignment = new NpcPlanSlotAssignment(plan, fleetDp);
        List<Candidate> waiting = assignment.byDeploymentPoints(ships, seed);
        assignment.fillMinimums(waiting);
        for (Candidate candidate : waiting) {
            assignment.place(candidate.ship(), assignment.slotWithRoomFor(candidate.ship()));
        }
        List<Placement> placements = new ArrayList<>();
        ships.forEach(ship -> placements.add(assignment.placementsByShip.get(ship.id())));
        return placements;
    }

    private List<Candidate> byDeploymentPoints(List<Ship> ships, long seed) {
        List<Ship> shuffled = new ArrayList<>(ships);
        Collections.shuffle(shuffled, Seeds.random(seed));
        List<Candidate> candidates = new ArrayList<>();
        for (int order = 0; order < shuffled.size(); order++) {
            candidates.add(new Candidate(shuffled.get(order), order));
        }
        candidates.sort(Comparator.comparing((Candidate candidate) -> candidate.ship().deploymentPoints()).reversed()
                .thenComparingInt(Candidate::order));
        return candidates;
    }

    private void fillMinimums(List<Candidate> waiting) {
        while (true) {
            Candidate bestCandidate = null;
            NpcPlanSlot bestSlot = null;
            float bestScore = 0f;
            for (NpcPlanSlot slot : plan.slots()) {
                if (filledDpBySlot.get(slot.id()) >= dpBoundsBySlot.get(slot.id()).min() - DP_TOLERANCE) {
                    continue;
                }
                for (Candidate candidate : waiting) {
                    float score = score(slot, candidate.ship().hull());
                    if (score > bestScore && hasRoom(slot, candidate.ship())) {
                        bestCandidate = candidate;
                        bestSlot = slot;
                        bestScore = score;
                    }
                }
            }
            if (bestCandidate == null) {
                return;
            }
            place(bestCandidate.ship(), bestSlot);
            waiting.remove(bestCandidate);
        }
    }

    private NpcPlanSlot slotWithRoomFor(Ship ship) {
        NpcPlanSlot bestSlot = null;
        float bestScore = 0f;
        for (NpcPlanSlot slot : plan.slots()) {
            float score = score(slot, ship.hull());
            if (score > bestScore && hasRoom(slot, ship)) {
                bestSlot = slot;
                bestScore = score;
            }
        }
        return bestSlot != null ? bestSlot : overflowSlotFor(ship);
    }

    private NpcPlanSlot overflowSlotFor(Ship ship) {
        for (NpcPlanSlot slot : plan.slots()) {
            if (slot.share().rest()) {
                return slot;
            }
        }
        NpcPlanSlot bestSlot = plan.slots().get(0);
        float bestScore = 0f;
        for (NpcPlanSlot slot : plan.slots()) {
            float score = score(slot, ship.hull());
            if (score > bestScore) {
                bestSlot = slot;
                bestScore = score;
            }
        }
        return bestSlot;
    }

    private boolean hasRoom(NpcPlanSlot slot, Ship ship) {
        return filledDpBySlot.get(slot.id()) + ship.deploymentPoints() <= dpBoundsBySlot.get(slot.id()).max() + DP_TOLERANCE;
    }

    private void place(Ship ship, NpcPlanSlot slot) {
        filledDpBySlot.merge(slot.id(), ship.deploymentPoints(), Float::sum);
        placementsByShip.put(ship.id(), new Placement(ship.id(), slot.id(), score(slot, ship.hull())));
    }
}
