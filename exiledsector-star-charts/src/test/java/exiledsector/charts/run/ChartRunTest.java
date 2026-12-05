package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import com.thoughtworks.xstream.XStream;
import exiledsector.MockSector;
import exiledsector.TestSaves;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.layout.ChartLayout;
import exiledsector.charts.objective.ChartObjectiveIntel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartRunTest {

    private MockSector mockSector;

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    private static ChartRun run(int entries) {
        return new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 100f, 200f, entries);
    }

    @Test
    void aNewRunIsOpenWithEveryEntryLeftAndDerivesItsIdsFromTheRunId() {
        ChartRun run = run(2);

        assertEquals(ChartRunState.OPEN, run.runState());
        assertEquals(2, run.entriesLeft());
        assertTrue(run.canEnter());
        assertEquals("exiledSector_chart_abc", run.systemId());
        assertEquals("exiledSector_chart_outer_abc", run.outerWormholeId());
        assertEquals("exiledSector_chart_inner_abc", run.innerWormholeId());
    }

    @Test
    void theRunsSystemIsTheSectorSystemWithItsSystemId() {
        ChartRun run = run(1);
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(mockSector.sector.getStarSystem(run.systemId())).thenReturn(system);

        assertSame(system, run.system(mockSector.sector));
        assertNull(new ChartRun("other", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1).system(mockSector.sector));
    }

    @Test
    void entriesBelowOneAreRaisedToOne() {
        assertEquals(1, run(0).entriesAllowed());
    }

    @Test
    void withOneEntryArrivingCollapsesTheOuterWormholeAndLeavingEndsTheRun() {
        ChartRun run = run(1);

        assertTrue(run.recordArrival(), "the last entry collapses the outer wormhole behind the player");
        assertEquals(ChartRunState.INSIDE, run.runState());
        assertTrue(run.isOuterCollapsed());
        run.requestReturn();

        assertEquals(ChartRunState.CLOSING, run.recordLeftSystem());
    }

    @Test
    void returningWithEntriesLeftKeepsTheRunOpenForAnotherEntry() {
        ChartRun run = run(2);

        assertFalse(run.recordArrival());
        run.requestReturn();
        assertEquals(ChartRunState.OPEN, run.recordLeftSystem());
        assertTrue(run.canEnter());
        assertTrue(run.recordArrival(), "the second and last entry collapses the outer wormhole");
        assertEquals(0, run.entriesLeft());
        assertFalse(run.canEnter());
    }

    @Test
    void leavingTheSystemWithoutReturningThroughTheWormholeEndsTheRunEvenWithEntriesLeft() {
        ChartRun run = run(3);
        run.recordArrival();

        assertEquals(ChartRunState.CLOSING, run.recordLeftSystem(), "death respawns and escapes close the run");
    }

    @Test
    void anAbortedReturnIsForgottenSoALaterEscapeStillClosesTheRun() {
        ChartRun run = run(3);
        run.recordArrival();
        run.requestReturn();
        run.cancelReturn();

        assertEquals(ChartRunState.CLOSING, run.recordLeftSystem());
    }

    @Test
    void collapsingTheOuterWormholeWorksOnlyFromOutside() {
        ChartRun outside = run(2);
        assertTrue(outside.collapseOuter());
        assertEquals(ChartRunState.CLOSING, outside.runState());
        assertFalse(outside.canEnter());

        ChartRun inside = run(2);
        inside.recordArrival();
        assertFalse(inside.collapseOuter());
        assertEquals(ChartRunState.INSIDE, inside.runState());
    }

    @Test
    void arrivalOnlyCountsFromTheOpenState() {
        ChartRun run = run(2);
        run.recordArrival();

        assertFalse(run.recordArrival());
        assertEquals(1, run.entriesUsed());
    }

    @Test
    void closingIsFinalOnceClosed() {
        ChartRun run = run(1);
        run.markClosed();
        run.beginClosing();
        run.resumeInside();

        assertEquals(ChartRunState.CLOSED, run.runState());
    }

    @Test
    void aClosingRunResumesInsideWhenTheSaveHasThePlayerInTheSystem() {
        ChartRun run = run(1);
        run.recordArrival();
        run.beginClosing();
        run.resumeInside();

        assertEquals(ChartRunState.INSIDE, run.runState());
    }

    @Test
    void anAdoptedRunIsInsideWithTheWayInCollapsed() {
        ChartRun adopted = ChartRun.adoptedWhileInside("xyz", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f);

        assertEquals(ChartRunState.INSIDE, adopted.runState());
        assertTrue(adopted.isOuterCollapsed());
        assertEquals(0, adopted.entriesLeft());
        adopted.requestReturn();
        assertEquals(ChartRunState.CLOSING, adopted.recordLeftSystem());
    }

    @Test
    void onlyOneRunCanBeStoredAtATime() {
        ChartRun first = run(1);
        ChartRun second = new ChartRun("def", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);

        assertTrue(ChartRuns.store(first));
        assertFalse(ChartRuns.store(second));
        assertSame(first, ChartRuns.currentOrNull());
    }

    @Test
    void deletingAnotherRunsRecordLeavesTheCurrentOneAlone() {
        ChartRuns.store(run(1));

        ChartRuns.delete("someone_else");
        assertTrue(ChartRuns.hasRun());
        ChartRuns.delete("abc");
        assertNull(ChartRuns.currentOrNull());
        assertFalse(mockSector.persistentData.containsKey(ChartRuns.DATA_KEY));
    }

    @Test
    void theRunRemembersItsLayoutSeedAndTypeAsPlainValues() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        assertFalse(run.hasLayout());

        run.recordLayout(new ChartLayout(-9L, StarSystemType.TRINARY_2CLOSE, true, new Vector2f(), null));

        assertTrue(run.hasLayout());
        assertEquals(-9L, run.layoutSeed());
        assertEquals("TRINARY_2CLOSE", run.layoutType());
        assertTrue(run.isLayoutGenerated());
    }

    @Test
    void theRecordKeyIsNotCountedByTheSaveCheckerMarker() {
        assertFalse(ChartRuns.DATA_KEY.startsWith(ChartIds.PREFIX));
    }

    @Test
    void theRunKeepsItsBossTypeForTheObjectiveDescription() {
        ChartRun fleetRun = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        fleetRun.recordContent(new ChartContent(4, "pirates", "b", 3, 2));
        ChartRun stationRun = new ChartRun("def", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        stationRun.recordContent(new ChartContent(4, "pirates", "s", ChartBossType.STATION, 3, 2, List.of()));
        ChartRun bosslessRun = new ChartRun("ghi", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        bosslessRun.recordContent(new ChartContent(4, "pirates", null, 3, 2));

        assertEquals(ChartBossType.FLEET, fleetRun.bossType());
        assertEquals(ChartBossType.STATION, stationRun.bossType());
        assertEquals("chart.objective.boss.fleet.description", ChartObjectiveIntel.descriptionKey(fleetRun));
        assertEquals("chart.objective.boss.station.description", ChartObjectiveIntel.descriptionKey(stationRun));
        assertEquals("chart.wormhole.dialog.stale", ChartObjectiveIntel.descriptionKey(bosslessRun));
    }

    @Test
    void theContentRecordKeepsOnlyIdsAndTracksTheObjectiveOnce() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        assertEquals(ChartTiers.LOWEST_TIER, run.tier());
        assertFalse(run.hasBoss());
        assertFalse(run.markObjectiveComplete());

        run.recordContent(new ChartContent(12, "remnant", "b", 5, 9));

        assertEquals(12, run.tier());
        assertEquals("remnant", run.contentFaction());
        assertTrue(run.hasBoss());
        assertEquals("b", run.bossFleetId());
        assertEquals(5, run.contentFleets());
        assertEquals(9, run.contentPois());
        assertTrue(run.markObjectiveComplete());
        assertFalse(run.markObjectiveComplete());
    }

    @Test
    void idsThatCannotBeJoinedSafelyAreDroppedAndABosslessRunNeverCompletes() {
        assertEquals("a|b", ChartRun.join(List.of("a", "", "x|y", "b")));
        assertNull(ChartRun.join(List.of()));
        assertEquals(List.of(), ChartRun.split(null));
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(40, null, null, 0, 0));
        assertEquals(ChartTiers.HIGHEST_TIER, run.tier());
        assertFalse(run.hasBoss());
        assertFalse(run.markObjectiveComplete());
    }

    @Test
    void anomalyStateIsKeptAsTextOnTheRunAndSurvivesASave() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);

        run.recordAnomalyState("relay_network.nav_buoy", "5");
        run.recordAnomalyState("relay_network.comm_relay", "2");
        run.recordAnomalyState("bad;key", "1");
        run.recordAnomalyState("relay_network.sensor_array", "a;b");
        ChartRun loaded = TestSaves.roundTrip(TestSaves.plain(), run);

        assertEquals("5", loaded.anomalyState("relay_network.nav_buoy"));
        assertEquals("2", loaded.anomalyState("relay_network.comm_relay"));
        assertNull(loaded.anomalyState("bad;key"));
        assertNull(loaded.anomalyState("relay_network.sensor_array"));
        loaded.recordAnomalyState("relay_network.nav_buoy", null);
        assertNull(loaded.anomalyState("relay_network.nav_buoy"));
        assertEquals("2", loaded.anomalyState("relay_network.comm_relay"));
    }

    @Test
    void savedAnomalyStateTextReadsAndWritesUnchanged() {
        XStream xstream = TestSaves.plain();
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordAnomalyState("relay_network.nav_buoy", "5");
        run.recordAnomalyState("relay_network.comm_relay", "2");
        String saved = xstream.toXML(run);
        assertTrue(saved.contains("<anomalyStates>relay_network.nav_buoy=5;relay_network.comm_relay=2</anomalyStates>"), saved);

        ChartRun loaded = (ChartRun) xstream.fromXML(saved.replace("relay_network.nav_buoy=5;relay_network.comm_relay=2",
                "b=x=y;;a=;=c;d"));
        assertEquals("x=y", loaded.anomalyState("b"));
        assertEquals("", loaded.anomalyState("a"));
        assertNull(loaded.anomalyState("d"));
        loaded.recordAnomalyState("e", "1");
        assertTrue(xstream.toXML(loaded).contains("<anomalyStates>b=x=y;a=;e=1</anomalyStates>"));
    }
}
