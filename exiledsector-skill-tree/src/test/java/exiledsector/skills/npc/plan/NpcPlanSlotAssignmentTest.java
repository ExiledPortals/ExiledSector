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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

        assertEquals(0.75f + NpcPlanSlotAssignment.COMPLEMENT_WEIGHT * 0.25f, NpcPlanSlotAssignment.score(beamAnchor, BEAM_CRUISER), TOLERANCE);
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
    void theSameSeedGivesTheSameAssignment() {
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            ships.add(ship("beam_" + index, BEAM_CRUISER, 10f));
        }

        List<NpcPlanSlotAssignment.Placement> first = NpcPlanSlotAssignment.assign(GAZE, ships, 7L);

        assertEquals(first, NpcPlanSlotAssignment.assign(GAZE, ships, 7L));
        assertEquals(4, countIn(slotsOf(first), "beam_anchor"));
    }

    private static NpcPlanHull hull(HullSize hullSize, int fighterBays, Map<WeaponType, Float> slotWeights) {
        return new NpcPlanHull(hullSize, true, false, new NpcHullFrame(false, false, fighterBays, false, slotWeights));
    }

    private static NpcPlanSlot slot(String slotId, Set<HullSize> hullSizes, NpcPlanShare share, NpcWeaponFamily mainGroup,
                                    Set<NpcWeaponFamily> complementGroups) {
        return new NpcPlanSlot(slotId, new NpcPlanHulls(hullSizes, Set.of(), Set.of()), share, mainGroup, complementGroups, NpcPlanRange.MID,
                null, null, Set.of(), Set.of(), Set.of(), Map.of(), Map.of(), 0f, 0f);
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
