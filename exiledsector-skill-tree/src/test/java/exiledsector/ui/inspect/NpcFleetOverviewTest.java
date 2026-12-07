package exiledsector.ui.inspect;

import exiledsector.i18n.Style;
import exiledsector.ui.inspect.NpcFleetOverview.FleetShip;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcFleetOverviewTest {

    @Test
    void anEliteShareShowsAsAWholePercentUpToTheFullBoost() {
        assertNull(NpcFleetOverview.elitePercent(0f));
        assertNull(NpcFleetOverview.elitePercent(0.004f));
        assertEquals(60, NpcFleetOverview.elitePercent(0.6f));
        assertEquals(100, NpcFleetOverview.elitePercent(1f));
        assertEquals(100, NpcFleetOverview.elitePercent(1.5f));
    }

    @Test
    void anEmptyFleetHasNoOverview() {
        assertNull(NpcFleetOverview.of(List.of()));
    }

    @Test
    void theFlagshipsRoleIsTheDoctrineEvenWhenOutnumbered() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip("artillery", 30, 40f, Map.of(), true),
                new FleetShip("brawler", 20, 10f, Map.of(), false),
                new FleetShip("brawler", 20, 10f, Map.of(), false)));

        assertEquals("artillery", overview.doctrineRoleId());
    }

    @Test
    void withoutARoledFlagshipTheMostCommonRoleIsTheDoctrine() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip(null, 30, 40f, Map.of(), true),
                new FleetShip("carrier", 20, 10f, Map.of(), false),
                new FleetShip("support", 20, 10f, Map.of(), false),
                new FleetShip("support", 20, 10f, Map.of(), false)));

        assertEquals("support", overview.doctrineRoleId());
    }

    @Test
    void rolesAreCountedMostCommonFirstAndShipsWithoutARoleAreLeftOut() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip("carrier", 20, 10f, Map.of(), false),
                new FleetShip("brawler", 20, 10f, Map.of(), false),
                new FleetShip(null, 20, 10f, Map.of(), false),
                new FleetShip("brawler", 20, 10f, Map.of(), false)));

        assertEquals(List.of("brawler", "carrier"), List.copyOf(overview.shipsByRole().keySet()));
        assertEquals(2, overview.shipsByRole().get("brawler"));
    }

    @Test
    void themesAreWeightedByEachShipsDeploymentPointsNotItsNodeCount() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip("brawler", 30, 40f, Map.of("armor", 2), false),
                new FleetShip("brawler", 30, 5f, Map.of("missile", 20, "shield", 10), false)));

        assertEquals(List.of("armor", "missile", "shield"), overview.mainThemes());
    }

    @Test
    void onlyTheTopThreeThemesAreShown() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip("brawler", 30, 10f, Map.of("armor", 4, "missile", 3, "shield", 2, "flux", 1), false)));

        assertEquals(List.of("armor", "missile", "shield"), overview.mainThemes());
    }

    @Test
    void levelsReportTheRangeTheFlagshipAndADeploymentPointWeightedAverage() {
        NpcFleetOverview overview = NpcFleetOverview.of(List.of(
                new FleetShip("brawler", 30, 30f, Map.of(), true),
                new FleetShip("brawler", 10, 10f, Map.of(), false)));

        assertEquals(10, overview.lowestLevel());
        assertEquals(30, overview.highestLevel());
        assertEquals(30, overview.flagshipLevel());
        assertEquals(25, overview.averageLevel());
    }

    @Test
    void shipsWithoutDeploymentPointsStillCountTowardsTheAverage() {
        assertEquals(15, NpcFleetOverview.averageLevel(List.of(FleetShip.levelOnly(10, 0f), FleetShip.levelOnly(20, 0f))));
        assertNull(NpcFleetOverview.averageLevel(List.of()));
    }

    @Test
    void theAverageIsColouredAgainstThePlayerFleetsAverage() {
        int margin = NpcFleetOverview.LEVEL_MARGIN;

        assertEquals(Style.HIGHLIGHT, NpcFleetOverview.averageStyle(20, null));
        assertEquals(Style.BAD, NpcFleetOverview.averageStyle(20 + margin, 20));
        assertEquals(Style.HIGHLIGHT, NpcFleetOverview.averageStyle(20 + margin - 1, 20));
        assertEquals(Style.HIGHLIGHT, NpcFleetOverview.averageStyle(20 - margin + 1, 20));
        assertEquals(Style.GOOD, NpcFleetOverview.averageStyle(20 - margin, 20));
    }
}
