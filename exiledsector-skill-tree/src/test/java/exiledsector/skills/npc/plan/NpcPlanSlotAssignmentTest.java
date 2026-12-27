package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcPlanSlotAssignmentTest {

    private static final float TOLERANCE = 0.0001f;
    private static final NpcPlanHull BEAM_CRUISER = hull(HullSize.CRUISER, 0, Map.of(WeaponType.ENERGY, 6f, WeaponType.MISSILE, 2f));
    private static final NpcPlanHull BALLISTIC_CRUISER = hull(HullSize.CRUISER, 0, Map.of(WeaponType.BALLISTIC, 6f, WeaponType.MISSILE, 2f));
    private static final NpcPlanHull BALLISTIC_DESTROYER = hull(HullSize.DESTROYER, 0, Map.of(WeaponType.BALLISTIC, 4f));
    private static final NpcPlanHull CARRIER = hull(HullSize.CRUISER, 2, Map.of(WeaponType.BALLISTIC, 1f));
    private static final NpcBuildPlan GAZE = new NpcBuildPlan("gaze", List.of(
            slot("beam_anchor", Set.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP), new NpcPlanShare(0.3f, 0.5f, false), NpcWeaponFamily.BEAM,
                    Set.of(NpcWeaponFamily.MISSILE)),
            slot("escort", Set.of(HullSize.DESTROYER), new NpcPlanShare(0.2f, 0.3f, false), NpcWeaponFamily.BALLISTIC, Set.of()),
            slot("line_holder", Set.of(), NpcPlanShare.REST_SHARE, NpcWeaponFamily.BALLISTIC, Set.of())));

    @Test
    void aHullScoresItsMainGroupMountShareWithAQuarterOfItsComplementAndZeroWhereItCannotMountTheMainGroup() {
        NpcPlanSlot beamAnchor = GAZE.slot("beam_anchor");

        assertEquals(0.75f + NpcShipBuild.COMPLEMENT_WEIGHT * 0.25f, NpcPlanSlotAssignment.score(beamAnchor, BEAM_CRUISER), TOLERANCE);
        assertEquals(0f, NpcPlanSlotAssignment.score(beamAnchor, BALLISTIC_CRUISER));
        assertEquals(0f, NpcPlanSlotAssignment.score(GAZE.slot("escort"), BALLISTIC_CRUISER));
        assertEquals(0f, NpcPlanSlotAssignment.score(slot("carrier", Set.of(), NpcPlanShare.REST_SHARE, NpcWeaponFamily.STRIKECRAFT, Set.of()),
                BEAM_CRUISER));
        assertEquals(1f, NpcPlanSlotAssignment.score(slot("carrier", Set.of(), NpcPlanShare.REST_SHARE, NpcWeaponFamily.STRIKECRAFT, Set.of()),
                CARRIER));
    }

    @Test
    void theRestSlotTakesWhatTheOtherSlotsLeave() {
        Map<String, NpcPlanSlotAssignment.SlotBounds> bounds = NpcPlanSlotAssignment.boundsOf(GAZE);

        assertEquals(new NpcPlanSlotAssignment.SlotBounds(0.3f, 0.5f), bounds.get("beam_anchor"));
        assertEquals(0.2f, bounds.get("line_holder").min(), TOLERANCE);
        assertEquals(0.5f, bounds.get("line_holder").max(), TOLERANCE);
    }

    @Test
    void minimumsFillFirstWithTheBestScoringHullsAndTheRestStaysWithinEachMaximum() {
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("beam_1", BEAM_CRUISER, 20f), ship("beam_2", BEAM_CRUISER, 20f),
                ship("beam_3", BEAM_CRUISER, 20f), ship("gun_1", BALLISTIC_DESTROYER, 10f), ship("gun_2", BALLISTIC_DESTROYER, 10f),
                ship("gun_3", BALLISTIC_CRUISER, 20f));

        Map<String, String> slots = slotsOf(NpcPlanSlotAssignment.assign(GAZE, ships, 1L));

        assertEquals(2, countIn(slots, "beam_anchor"));
        assertEquals(2, countIn(slots, "escort"));
        assertEquals("line_holder", slots.get("gun_3"));
        assertEquals(2, countIn(slots, "line_holder"));
    }

    @Test
    void aHullThatFitsNoSlotTakesTheRestSlotAndIsMarkedAsNotFitting() {
        NpcBuildPlan beamOnly = new NpcBuildPlan("beams", List.of(
                slot("beam_anchor", Set.of(), new NpcPlanShare(0.5f, 1f, false), NpcWeaponFamily.BEAM, Set.of()),
                slot("carrier", Set.of(), NpcPlanShare.REST_SHARE, NpcWeaponFamily.STRIKECRAFT, Set.of())));

        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(beamOnly,
                List.of(ship("beam", BEAM_CRUISER, 20f), ship("gun", BALLISTIC_CRUISER, 20f)), 1L);

        assertEquals("beam_anchor", placements.get(0).slotId());
        assertTrue(placements.get(0).fits());
        assertEquals("carrier", placements.get(1).slotId());
        assertFalse(placements.get(1).fits());
    }

    @Test
    void aHullTheRestSlotsBuildaroundTurnsAwayNeverOverflowsIntoASlotThatDoesNotAdmitIt() {
        NpcBuildaround boltCoherers = NpcBuildaround.ofNodes("bolt_coherer_gunline", List.of("modular_bolt_coherer"), null);
        NpcShipBuild gunBuild = NpcTestPlans.shipBuild("gun_line", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BALLISTIC,
                Set.of(), NpcPlanRange.MID);
        NpcBuildPlan strikersAndLine = new NpcBuildPlan("strikers_and_line", List.of(
                slot("frigate_striker", Set.of(HullSize.FRIGATE), new NpcPlanShare(0.35f, 0.6f, false), NpcWeaponFamily.BALLISTIC, Set.of()),
                new NpcPlanSlot("shield_line", NpcPlanShare.REST_SHARE, List.of(gunBuild), Map.of(), Map.of(), boltCoherers)));

        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(strikersAndLine,
                List.of(new NpcPlanSlotAssignment.Ship("gun", BALLISTIC_CRUISER, 20f, buildaround -> false)), 1L);

        assertNull(placements.get(0).slotId());
        assertFalse(placements.get(0).fits());
    }

    @Test
    void theSameSeedGivesTheSameAssignment() {
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            ships.add(ship("beam_" + index, BEAM_CRUISER, 10f));
        }

        List<NpcPlanSlotAssignment.Placement> first = NpcPlanSlotAssignment.assign(GAZE, ships, 7L);

        assertEquals(first, NpcPlanSlotAssignment.assign(GAZE, ships, 7L));
        assertEquals(4, countIn(slotsOf(first), "beam_anchor"));
    }

    @Test
    void aHullThatCannotMeetASlotsBuildaroundNeverJoinsItEvenAsOverflow() {
        NpcBuildaround lionsGaze = NpcBuildaround.ofNodes("lions_gaze_battery", List.of("lions_gaze"), null);
        NpcShipBuild beamBuild = NpcTestPlans.shipBuild("beam_artillery", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BEAM,
                Set.of(), NpcPlanRange.LONG);
        NpcBuildPlan gazeOnly = new NpcBuildPlan("gaze_only", List.of(
                new NpcPlanSlot("beam_anchor", NpcPlanShare.REST_SHARE, List.of(beamBuild), Map.of(), Map.of(), lionsGaze)));
        NpcPlanSlotAssignment.Ship turnedAway = new NpcPlanSlotAssignment.Ship("turned_away", BEAM_CRUISER, 20f, buildaround -> false);
        NpcPlanSlotAssignment.Ship meetsIt = new NpcPlanSlotAssignment.Ship("meets_it", BEAM_CRUISER, 20f, buildaround -> true);

        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(gazeOnly, List.of(turnedAway, meetsIt), 1L);

        assertEquals("beam_anchor", placements.get(1).slotId());
        assertEquals("beam_artillery", placements.get(1).buildId());
        assertEquals(null, placements.get(0).slotId());
    }

    @Test
    void aShipRollsOneOfItsSlotsBuildaroundsAmongThoseItCanMeet() {
        NpcBuildaround lionsGaze = NpcBuildaround.ofNodes("lions_gaze_battery", List.of("lions_gaze"), null);
        NpcBuildaround shieldTank = NpcBuildaround.ofNodes("shield_tank", List.of("hardened_shields"), null);
        NpcShipBuild beamBuild = NpcTestPlans.shipBuild("beam_artillery", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BEAM,
                Set.of(), NpcPlanRange.LONG);
        NpcBuildPlan line = new NpcBuildPlan("line", List.of(new NpcPlanSlot("shield_line", NpcPlanShare.REST_SHARE, List.of(beamBuild), Map.of(), Map.of(),
                List.of(new NpcWeightedBuildaround(lionsGaze, 1f), new NpcWeightedBuildaround(shieldTank, 1f)), 0f)));
        NpcPlanSlotAssignment.Ship tankOnly = new NpcPlanSlotAssignment.Ship("tank_only", BEAM_CRUISER, 20f, buildaround -> buildaround == shieldTank);
        NpcPlanSlotAssignment.Ship neither = new NpcPlanSlotAssignment.Ship("neither", BEAM_CRUISER, 20f, buildaround -> false);
        List<NpcPlanSlotAssignment.Ship> either = IntStream.range(0, 20)
                .mapToObj(index -> new NpcPlanSlotAssignment.Ship("either_" + index, BEAM_CRUISER, 20f, buildaround -> true)).toList();
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>(List.of(tankOnly, neither));
        ships.addAll(either);

        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(line, ships, 3L);

        assertEquals("shield_tank", placements.get(0).buildaroundId());
        assertNull(placements.get(1).slotId());
        assertNull(placements.get(1).buildaroundId());
        assertEquals(Set.of("lions_gaze_battery", "shield_tank"),
                placements.subList(2, placements.size()).stream().map(NpcPlanSlotAssignment.Placement::buildaroundId).collect(Collectors.toSet()));
        assertEquals(placements, NpcPlanSlotAssignment.assign(line, ships, 3L));
    }

    @Test
    void aHullWithAHullModItsSlotsBuildaroundPrefersBuiltInIsPlacedThereBeforeAnEquallyGoodHull() {
        NpcPlanHull ruggedCruiser = new NpcPlanHull(HullSize.CRUISER, true, false,
                new NpcHullFrame(false, false, 0, false, Map.of(WeaponType.BALLISTIC, 6f, WeaponType.MISSILE, 2f)), 0f, null, Set.of("rugged"));
        NpcBuildaround scarredTank = new NpcBuildaround("scarred_tank", List.of(NpcRequiredNode.always("heavy_armor")), List.of(), null, null, Map.of(),
                Map.of(), List.of(), null, Set.of(), null, null, NpcBuildaround.ANY_D_MODS, Set.of("rugged"));
        NpcShipBuild gunBuild = NpcTestPlans.shipBuild("gun_build", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BALLISTIC,
                Set.of(), NpcPlanRange.MID);
        NpcBuildPlan tankAndLine = new NpcBuildPlan("tank_and_line", List.of(
                new NpcPlanSlot("line", new NpcPlanShare(0.5f, 0.5f, false), List.of(gunBuild), Map.of(), Map.of(), (NpcBuildaround) null),
                new NpcPlanSlot("tank", new NpcPlanShare(0.5f, 0.5f, false), List.of(gunBuild), Map.of(), Map.of(), scarredTank)));
        List<NpcPlanSlotAssignment.Ship> ships = List.of(ship("plain", BALLISTIC_CRUISER, 20f), ship("rugged", ruggedCruiser, 20f));

        for (long seed = 1L; seed <= 6L; seed++) {
            Map<String, String> slots = slotsOf(NpcPlanSlotAssignment.assign(tankAndLine, ships, seed));

            assertEquals("tank", slots.get("rugged"));
            assertEquals("line", slots.get("plain"));
        }
    }

    @Test
    void aShipTakesTheShipBuildOfItsSlotThatSuitsItsHullBest() {
        NpcShipBuild beamBuild = NpcTestPlans.shipBuild("beam_build", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BEAM,
                Set.of(), NpcPlanRange.LONG);
        NpcShipBuild gunBuild = NpcTestPlans.shipBuild("gun_build", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BALLISTIC,
                Set.of(), NpcPlanRange.MID);
        NpcBuildPlan either = new NpcBuildPlan("either", List.of(NpcTestPlans.slot("line", NpcPlanShare.REST_SHARE, beamBuild, gunBuild)));

        List<NpcPlanSlotAssignment.Placement> placements = NpcPlanSlotAssignment.assign(either,
                List.of(ship("beam", BEAM_CRUISER, 20f), ship("gun", BALLISTIC_CRUISER, 20f)), 1L);

        assertEquals("beam_build", placements.get(0).buildId());
        assertEquals("gun_build", placements.get(1).buildId());
    }

    private static NpcPlanHull hull(HullSize hullSize, int fighterBays, Map<WeaponType, Float> slotWeights) {
        return new NpcPlanHull(hullSize, true, false, new NpcHullFrame(false, false, fighterBays, false, slotWeights), 0f);
    }

    private static NpcPlanSlot slot(String slotId, Set<HullSize> hullSizes, NpcPlanShare share, NpcWeaponFamily mainGroup,
                                    Set<NpcWeaponFamily> complementGroups) {
        return NpcTestPlans.slot(slotId, share,
                NpcTestPlans.shipBuild(slotId, new NpcPlanHulls(hullSizes, Set.of(), Set.of()), mainGroup, complementGroups, NpcPlanRange.MID));
    }

    private static NpcPlanSlotAssignment.Ship ship(String shipId, NpcPlanHull hull, float deploymentPoints) {
        return new NpcPlanSlotAssignment.Ship(shipId, hull, deploymentPoints);
    }

    private static Map<String, String> slotsOf(List<NpcPlanSlotAssignment.Placement> placements) {
        Map<String, String> slots = new HashMap<>();
        placements.forEach(placement -> slots.put(placement.shipId(), placement.slotId()));
        return slots;
    }

    private static long countIn(Map<String, String> slots, String slotId) {
        return slots.values().stream().filter(slotId::equals).count();
    }
}
