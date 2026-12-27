package exiledsector.skills.npc.plan;

import exiledsector.Seeds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class NpcPlanSwaps {

    private static final float DP_TOLERANCE = 0.0001f;

    public record Offer(String hullId, NpcPlanHull hull, float deploymentPoints, Predicate<NpcBuildaround> meetsBuildaround) {

        NpcPlanSlotAssignment.Ship asShip(String shipId) {
            return new NpcPlanSlotAssignment.Ship(shipId, hull, deploymentPoints, meetsBuildaround);
        }
    }

    public record Swap(String shipId, String hullId) {
    }

    private record SlotFill(float filledDp, float targetDp, boolean rest) {

        float missingDp() {
            return rest ? 0f : roomDp();
        }

        float roomDp() {
            return targetDp - filledDp;
        }

        boolean spares(float deploymentPoints) {
            return rest || filledDp - deploymentPoints >= targetDp - DP_TOLERANCE;
        }
    }

    private record FleetFill(Map<String, NpcPlanSlotAssignment.Placement> placementsByShip, Map<String, SlotFill> fillsBySlot) {

        static FleetFill of(NpcBuildPlan plan, List<NpcPlanSlotAssignment.Ship> fleet, long seed) {
            float fleetDp = 0f;
            Map<String, Float> deploymentPointsByShip = new HashMap<>();
            for (NpcPlanSlotAssignment.Ship ship : fleet) {
                fleetDp += ship.deploymentPoints();
                deploymentPointsByShip.put(ship.id(), ship.deploymentPoints());
            }
            Map<String, NpcPlanSlotAssignment.Placement> placementsByShip = new HashMap<>();
            Map<String, Float> filledDpBySlot = new HashMap<>();
            for (NpcPlanSlotAssignment.Placement placement : NpcPlanSlotAssignment.assign(plan, fleet, seed)) {
                placementsByShip.put(placement.shipId(), placement);
                if (placement.fits()) {
                    filledDpBySlot.merge(placement.slotId(), deploymentPointsByShip.get(placement.shipId()), Float::sum);
                }
            }
            Map<String, SlotFill> fillsBySlot = new HashMap<>();
            float totalDp = fleetDp;
            NpcPlanSlotAssignment.targetsOf(plan).forEach((slotId, target) -> fillsBySlot.put(slotId,
                    new SlotFill(filledDpBySlot.getOrDefault(slotId, 0f), target * totalDp, plan.slot(slotId).share().rest())));
            return new FleetFill(placementsByShip, fillsBySlot);
        }

        SlotFill fillOf(NpcPlanSlot slot) {
            return fillsBySlot.get(slot.id());
        }

        boolean unslotted(NpcPlanSlotAssignment.Ship ship) {
            return placementsByShip.get(ship.id()).slotId() == null;
        }

        String fittingSlotIdOf(NpcPlanSlotAssignment.Ship ship) {
            NpcPlanSlotAssignment.Placement placement = placementsByShip.get(ship.id());
            return placement.fits() ? placement.slotId() : null;
        }

        float scoreOf(NpcPlanSlotAssignment.Ship ship) {
            return placementsByShip.get(ship.id()).score();
        }
    }

    private NpcPlanSwaps() {
    }

    public static List<Swap> swaps(NpcBuildPlan plan, List<NpcPlanSlotAssignment.Ship> ships, List<Offer> offers, Set<String> keptShipIds, long seed) {
        List<NpcPlanSlotAssignment.Ship> fleet = new ArrayList<>(ships);
        List<Offer> shuffledOffers = new ArrayList<>(offers);
        Collections.shuffle(shuffledOffers, Seeds.random(seed));
        Map<String, List<Offer>> fittingOffersBySlot = new HashMap<>();
        for (NpcPlanSlot slot : plan.slots()) {
            fittingOffersBySlot.put(slot.id(), shuffledOffers.stream().filter(offer -> fits(slot, offer)).toList());
        }
        Set<String> settledShipIds = new HashSet<>(keptShipIds);
        List<Swap> swaps = new ArrayList<>();
        for (int round = 0; round < ships.size(); round++) {
            FleetFill fleetFill = FleetFill.of(plan, fleet, seed);
            NpcPlanSlot shortSlot = shortestSlot(plan, fleetFill, fittingOffersBySlot);
            NpcPlanSlotAssignment.Ship replaced = shortSlot == null ? null : replaceableShip(plan, fleet, fleetFill, shortSlot, settledShipIds);
            if (replaced == null) {
                break;
            }
            Offer offer = closestOffer(fleetFill.fillOf(shortSlot), replaced, fittingOffersBySlot.get(shortSlot.id()));
            fleet.set(fleet.indexOf(replaced), offer.asShip(replaced.id()));
            settledShipIds.add(replaced.id());
            swaps.add(new Swap(replaced.id(), offer.hullId()));
        }
        while (true) {
            FleetFill fleetFill = FleetFill.of(plan, fleet, seed);
            NpcPlanSlotAssignment.Ship unslotted = fleet.stream().filter(ship -> !settledShipIds.contains(ship.id()) && fleetFill.unslotted(ship))
                    .findFirst().orElse(null);
            NpcPlanSlot roomiestSlot = unslotted == null ? null : roomiestSlot(plan, fleetFill, fittingOffersBySlot);
            if (roomiestSlot == null) {
                return swaps;
            }
            Offer offer = closestOffer(fleetFill.fillOf(roomiestSlot), unslotted, fittingOffersBySlot.get(roomiestSlot.id()));
            fleet.set(fleet.indexOf(unslotted), offer.asShip(unslotted.id()));
            settledShipIds.add(unslotted.id());
            swaps.add(new Swap(unslotted.id(), offer.hullId()));
        }
    }

    private static NpcPlanSlot roomiestSlot(NpcBuildPlan plan, FleetFill fleetFill, Map<String, List<Offer>> fittingOffersBySlot) {
        NpcPlanSlot roomiestSlot = null;
        float mostRoomDp = Float.NEGATIVE_INFINITY;
        for (NpcPlanSlot slot : plan.slots()) {
            float roomDp = fleetFill.fillOf(slot).roomDp();
            if (roomDp > mostRoomDp && !fittingOffersBySlot.get(slot.id()).isEmpty()) {
                roomiestSlot = slot;
                mostRoomDp = roomDp;
            }
        }
        return roomiestSlot;
    }

    private static NpcPlanSlot shortestSlot(NpcBuildPlan plan, FleetFill fleetFill, Map<String, List<Offer>> fittingOffersBySlot) {
        NpcPlanSlot shortSlot = null;
        float mostMissingDp = DP_TOLERANCE;
        for (NpcPlanSlot slot : plan.slots()) {
            float missingDp = fleetFill.fillOf(slot).missingDp();
            if (missingDp > mostMissingDp && !fittingOffersBySlot.get(slot.id()).isEmpty()) {
                shortSlot = slot;
                mostMissingDp = missingDp;
            }
        }
        return shortSlot;
    }

    private static NpcPlanSlotAssignment.Ship replaceableShip(NpcBuildPlan plan, List<NpcPlanSlotAssignment.Ship> fleet, FleetFill fleetFill,
                                                              NpcPlanSlot shortSlot, Set<String> settledShipIds) {
        return fleet.stream()
                .filter(ship -> !settledShipIds.contains(ship.id()) && mayGive(plan, fleetFill, shortSlot, ship))
                .min(Comparator.comparing((NpcPlanSlotAssignment.Ship ship) -> fleetFill.fittingSlotIdOf(ship) != null)
                        .thenComparingDouble(fleetFill::scoreOf))
                .orElse(null);
    }

    private static boolean mayGive(NpcBuildPlan plan, FleetFill fleetFill, NpcPlanSlot shortSlot, NpcPlanSlotAssignment.Ship ship) {
        String slotId = fleetFill.fittingSlotIdOf(ship);
        if (slotId == null) {
            return true;
        }
        return !slotId.equals(shortSlot.id()) && fleetFill.fillOf(plan.slot(slotId)).spares(ship.deploymentPoints());
    }

    private static Offer closestOffer(SlotFill shortFill, NpcPlanSlotAssignment.Ship replaced, List<Offer> fittingOffers) {
        return fittingOffers.stream()
                .min(Comparator.comparing((Offer offer) -> offer.deploymentPoints() > shortFill.roomDp() + DP_TOLERANCE)
                        .thenComparingDouble(offer -> Math.abs(offer.deploymentPoints() - replaced.deploymentPoints())))
                .orElseThrow();
    }

    private static boolean fits(NpcPlanSlot slot, Offer offer) {
        return NpcPlanSlotAssignment.score(slot, offer.asShip(offer.hullId())) > 0f;
    }
}
