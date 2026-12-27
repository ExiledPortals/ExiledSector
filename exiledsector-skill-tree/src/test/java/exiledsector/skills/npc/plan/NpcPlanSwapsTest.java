package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcPlanSwapsTest {

    private static final NpcPlanHull BEAM_CRUISER = hull(HullSize.CRUISER, Map.of(WeaponType.ENERGY, 6f));
    private static final NpcPlanHull BEAM_DESTROYER = hull(HullSize.DESTROYER, Map.of(WeaponType.ENERGY, 4f));
    private static final NpcPlanHull BALLISTIC_CRUISER = hull(HullSize.CRUISER, Map.of(WeaponType.BALLISTIC, 6f, WeaponType.MISSILE, 2f));
    private static final NpcPlanHull BALLISTIC_DESTROYER = hull(HullSize.DESTROYER, Map.of(WeaponType.BALLISTIC, 4f));
    private static final List<NpcPlanSwaps.Offer> OFFERS = List.of(offer("beam_cruiser", BEAM_CRUISER, 20f),
            offer("beam_destroyer", BEAM_DESTROYER, 10f), offer("gun_cruiser", BALLISTIC_CRUISER, 20f));

    @Test
    void shipsAreSwappedForFittingHullsUntilEveryMinimumIsMetAndTheFlagshipStays() {
        NpcBuildPlan plan = plan(Set.of());
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BALLISTIC_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f),
                ship("gun_2", BALLISTIC_CRUISER, 20f), ship("gun_3", BALLISTIC_CRUISER, 20f));

        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(plan, ships, OFFERS, Set.of("flagship"), 1L);

        assertEquals(2, swaps.size());
        assertTrue(swaps.stream().noneMatch(swap -> swap.shipId().equals("flagship")));
        assertTrue(swaps.stream().allMatch(swap -> swap.hullId().equals("beam_cruiser")));
        assertTrue(strikerShare(plan, applied(ships, swaps)) >= 0.35f);
    }

    @Test
    void shipsNoSlotTakesGoFirstForTheClosestDeploymentPoints() {
        NpcBuildPlan plan = plan(Set.of(HullSize.CRUISER));
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BALLISTIC_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f),
                ship("escort", BALLISTIC_DESTROYER, 10f));

        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(plan, ships, OFFERS, Set.of("flagship"), 1L);

        assertEquals(new NpcPlanSwaps.Swap("escort", "beam_destroyer"), swaps.get(0));
    }

    @Test
    void aShipNoSlotTakesIsSwappedIntoTheRoomiestSlotEvenWhenEveryMinimumIsMet() {
        NpcBuildPlan plan = new NpcBuildPlan("strike", List.of(
                slot("striker", Set.of(HullSize.CRUISER), new NpcPlanShare(0.35f, false, false), NpcWeaponFamily.BEAM),
                slot("line", Set.of(HullSize.CRUISER), NpcPlanShare.REST_SHARE, NpcWeaponFamily.BALLISTIC)));
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BEAM_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f),
                ship("escort", BALLISTIC_DESTROYER, 10f));

        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(plan, ships, OFFERS, Set.of("flagship"), 1L);

        assertEquals(List.of("escort"), swaps.stream().map(NpcPlanSwaps.Swap::shipId).toList());
        assertTrue(Set.of("beam_cruiser", "gun_cruiser").contains(swaps.get(0).hullId()));
    }

    @Test
    void aCivilianShipIsSwappedForAHullThatTakesASlot() {
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BEAM_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f),
                NpcPlanSlotAssignment.Ship.civilian("tanker", 10f));

        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(plan(Set.of()), ships, OFFERS, Set.of("flagship"), 1L);

        assertEquals(List.of("tanker"), swaps.stream().map(NpcPlanSwaps.Swap::shipId).toList());
        assertTrue(NpcPlanSlotAssignment.assign(plan(Set.of()), applied(ships, swaps), 1L).stream().allMatch(placement -> placement.slotId() != null));
    }

    @Test
    void aFleetThatAlreadyMeetsEveryMinimumKeepsItsShips() {
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BEAM_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f));

        assertEquals(List.of(), NpcPlanSwaps.swaps(plan(Set.of()), ships, OFFERS, Set.of("flagship"), 1L));
    }

    @Test
    void noShipIsSwappedWhenNoOfferedHullFitsTheShortSlot() {
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("flagship", BALLISTIC_CRUISER, 20f), ship("gun_1", BALLISTIC_CRUISER, 20f));

        assertEquals(List.of(), NpcPlanSwaps.swaps(plan(Set.of()), ships, List.of(offer("gun_cruiser", BALLISTIC_CRUISER, 20f)),
                Set.of("flagship"), 1L));
    }

    private static NpcBuildPlan plan(Set<HullSize> restHullSizes) {
        return new NpcBuildPlan("strike", List.of(
                slot("striker", Set.of(), new NpcPlanShare(0.35f, false, false), NpcWeaponFamily.BEAM),
                slot("line", restHullSizes, NpcPlanShare.REST_SHARE, NpcWeaponFamily.BALLISTIC)));
    }

    private static float strikerShare(NpcBuildPlan plan, List<NpcPlanSlotAssignment.Ship> ships) {
        float strikerDp = 0f;
        float fleetDp = 0f;
        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(plan, ships, 1L);
        for (int index = 0; index < ships.size(); index++) {
            fleetDp += ships.get(index).deploymentPoints();
            if ("striker".equals(placements.get(index).slotId())) {
                strikerDp += ships.get(index).deploymentPoints();
            }
        }
        return strikerDp / fleetDp;
    }

    private static List<NpcPlanSlotAssignment.Ship> applied(List<NpcPlanSlotAssignment.Ship> ships, List<NpcPlanSwaps.Swap> swaps) {
        List<NpcPlanSlotAssignment.Ship> swapped = new ArrayList<>(ships);
        for (NpcPlanSwaps.Swap swap : swaps) {
            NpcPlanSwaps.Offer offer = OFFERS.stream().filter(candidate -> candidate.hullId().equals(swap.hullId())).findFirst().orElseThrow();
            for (int index = 0; index < swapped.size(); index++) {
                if (swapped.get(index).id().equals(swap.shipId())) {
                    swapped.set(index, offer.asShip(swap.shipId()));
                }
            }
        }
        return swapped;
    }

    private static NpcPlanHull hull(HullSize hullSize, Map<WeaponType, Float> slotWeights) {
        return new NpcPlanHull(hullSize, true, false, new NpcHullFrame(false, false, 0, false, slotWeights), 0f);
    }

    private static NpcPlanSlot slot(String slotId, Set<HullSize> hullSizes, NpcPlanShare share, NpcWeaponFamily mainGroup) {
        return NpcTestPlans.slot(slotId, share,
                NpcTestPlans.shipBuild(slotId, new NpcPlanHulls(hullSizes, Set.of(), Set.of()), mainGroup, Set.of(), NpcPlanRange.MID));
    }

    private static NpcPlanSlotAssignment.Ship ship(String shipId, NpcPlanHull hull, float deploymentPoints) {
        return new NpcPlanSlotAssignment.Ship(shipId, hull, deploymentPoints);
    }

    private static NpcPlanSwaps.Offer offer(String hullId, NpcPlanHull hull, float deploymentPoints) {
        return new NpcPlanSwaps.Offer(hullId, hull, deploymentPoints, buildaround -> true);
    }
}
