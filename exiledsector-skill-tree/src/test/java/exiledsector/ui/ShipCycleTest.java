package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ui.refit.RefitFleetList;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class ShipCycleTest {

    @Test
    void nextWrapsPastTheLastShip() {
        assertEquals(0, ShipCycle.targetIndex(3, 2, 1, index -> true));
        assertEquals(2, ShipCycle.targetIndex(3, 1, 1, index -> true));
    }

    @Test
    void previousWrapsPastTheFirstShip() {
        assertEquals(2, ShipCycle.targetIndex(3, 0, -1, index -> true));
        assertEquals(0, ShipCycle.targetIndex(3, 1, -1, index -> true));
    }

    @Test
    void skipsUnwantedShips() {
        assertEquals(3, ShipCycle.targetIndex(5, 0, 1, index -> index == 3));
        assertEquals(3, ShipCycle.targetIndex(5, 0, -1, index -> index == 3));
    }

    @Test
    void neverReturnsTheShownShip() {
        assertEquals(-1, ShipCycle.targetIndex(1, 0, 1, index -> true));
        assertEquals(-1, ShipCycle.targetIndex(4, 2, 1, index -> index == 2));
    }

    @Test
    void startsFromTheEndsWhenNoShipIsShown() {
        assertEquals(0, ShipCycle.targetIndex(3, -1, 1, index -> true));
        assertEquals(2, ShipCycle.targetIndex(3, -1, -1, index -> true));
    }

    @Test
    void emptyFleetHasNoTarget() {
        assertEquals(-1, ShipCycle.targetIndex(0, -1, 1, index -> true));
    }

    @Test
    void cyclingSkipsShipsWhoseTreeIsLocked() {
        FleetMemberAPI shown = mock(FleetMemberAPI.class);
        FleetMemberAPI locked = mock(FleetMemberAPI.class);
        FleetMemberAPI open = mock(FleetMemberAPI.class);
        RefitFleetList.Roster roster = new RefitFleetList.Roster(List.of(shown, locked, open), 0, 0);

        FleetMemberAPI target = ShipCycle.target(roster, ShipCycle.Action.NEXT, member -> member != locked, member -> false);

        assertSame(open, target);
    }

    @Test
    void unusedPointsJumpPicksTheNextShipWithUnusedPoints() {
        FleetMemberAPI shown = mock(FleetMemberAPI.class);
        FleetMemberAPI spent = mock(FleetMemberAPI.class);
        FleetMemberAPI unused = mock(FleetMemberAPI.class);
        FleetMemberAPI lockedUnused = mock(FleetMemberAPI.class);
        RefitFleetList.Roster roster = new RefitFleetList.Roster(List.of(shown, lockedUnused, spent, unused), 0, 0);
        Set<FleetMemberAPI> withUnusedPoints = Set.of(unused, lockedUnused);

        FleetMemberAPI target = ShipCycle.target(roster, ShipCycle.Action.NEXT_WITH_UNUSED_POINTS, member -> member != lockedUnused,
                withUnusedPoints::contains);

        assertSame(unused, target);
    }

    @Test
    void unusedPointsJumpFindsNothingWhenOnlyTheShownShipHasPoints() {
        FleetMemberAPI shown = mock(FleetMemberAPI.class);
        FleetMemberAPI spent = mock(FleetMemberAPI.class);
        RefitFleetList.Roster roster = new RefitFleetList.Roster(List.of(shown, spent), 0, 0);

        assertNull(ShipCycle.target(roster, ShipCycle.Action.NEXT_WITH_UNUSED_POINTS, member -> true, member -> member == shown));
    }
}
