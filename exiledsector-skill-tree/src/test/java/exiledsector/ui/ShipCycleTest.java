package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ui.refit.RefitFleetList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class ShipCycleTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "next wraps past the last ship, 3, 2, 1, all, 0",
            "next steps forward, 3, 1, 1, all, 2",
            "previous wraps past the first ship, 3, 0, -1, all, 2",
            "previous steps back, 3, 1, -1, all, 0",
            "next skips unwanted ships, 5, 0, 1, 3, 3",
            "previous skips unwanted ships, 5, 0, -1, 3, 3",
            "a lone shown ship is never returned, 1, 0, 1, all, -1",
            "the shown ship is never returned even when it is the only wanted one, 4, 2, 1, 2, -1",
            "next starts from the first ship when none is shown, 3, -1, 1, all, 0",
            "previous starts from the last ship when none is shown, 3, -1, -1, all, 2",
            "an empty fleet has no target, 0, -1, 1, all, -1"
    })
    void targetIndexStepsToTheNearestWantedShipOtherThanTheShownOne(String scenario, int count, int shown, int step, String wantedIndex,
                                                                    int expected) {
        IntPredicate wanted = "all".equals(wantedIndex) ? index -> true : index -> index == Integer.parseInt(wantedIndex);

        assertEquals(expected, ShipCycle.targetIndex(count, shown, step, wanted));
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
