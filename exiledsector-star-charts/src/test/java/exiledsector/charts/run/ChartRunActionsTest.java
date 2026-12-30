package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.layout.ChartLayoutRequest;
import exiledsector.charts.layout.FakeChartLayoutEngine;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartRunActionsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SectorAPI sector;
    private LocationAPI hyperspace;
    private StarSystemAPI system;
    private CampaignFleetAPI playerFleet;
    private CustomCampaignEntityAPI outer;

    @BeforeEach
    void setUp() {
        sector = game.sector();
        hyperspace = mock(LocationAPI.class);
        system = mock(StarSystemAPI.class);
        playerFleet = game.playerFleet();
        outer = mock(CustomCampaignEntityAPI.class);
        when(hyperspace.isHyperspace()).thenReturn(true);
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(sector.createStarSystem(anyString())).thenReturn(system);
        when(system.getLocation()).thenReturn(new Vector2f());
        when(system.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        when(system.initStar(anyString(), anyString(), anyFloat(), anyFloat())).thenReturn(mock(PlanetAPI.class));
        when(system.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(mock(CustomCampaignEntityAPI.class));
        when(hyperspace.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(outer);
        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(500f, 600f));
        when(system.getStar()).thenReturn(mock(PlanetAPI.class));
        FakeChartLayoutEngine.install(FakeChartLayoutEngine.doingNothing());
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
    }

    private ChartRunActions.OpenResult openBesidePlayer(int entriesAllowed, long seed) {
        Random random = new Random(seed);
        return ChartRunActions.openBesidePlayer(sector, entriesAllowed, random, new ChartLayoutRequest(random.nextLong(), null));
    }

    @Test
    void opensARunBesideThePlayerAndStoresOnlyItsIds() {
        assertEquals(ChartRunActions.OpenResult.OPENED, openBesidePlayer(3, 1));

        ChartRun run = ChartRuns.currentOrNull();
        assertNotNull(run);
        assertEquals(ChartRunState.OPEN, run.runState());
        assertEquals(3, run.entriesAllowed());
        assertEquals(ChartIds.HYPERSPACE_LOCATION_ID, run.originLocationId());
        assertEquals(500f, run.originX());
        assertEquals(600f, run.originY());
        verify(hyperspace).addCustomEntity(eq(run.outerWormholeId()), anyString(), eq(ChartIds.WORMHOLE_TYPE), anyString());
        verify(system).setOptionalUniqueId(run.systemId());
    }

    @Test
    void aFailedOpenCleansUpAndLeavesNoRecord() {
        when(sector.createStarSystem(anyString())).thenThrow(new IllegalStateException("engine changed"));

        assertEquals(ChartRunActions.OpenResult.FAILED, openBesidePlayer(1, 1));
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void cannotEnterWithoutTheEntryFuel() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        when(sector.getStarSystem(run.systemId())).thenReturn(system);
        when(game.cargo().getFuel()).thenReturn(ChartEntryFuel.cost(run) - 1f);

        assertFalse(ChartRunActions.enter(sector, run, outer));
        verify(sector, never()).doHyperspaceTransition(any(), any(), any());
    }

    @Test
    void cannotEnterWithoutEntriesLeft() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.collapseOuter();

        assertFalse(ChartRunActions.enter(sector, run, outer));
        verify(sector, never()).doHyperspaceTransition(any(), any(), any());
    }

    @Test
    void returningToAVanishedOriginFallsBackToTheRespawnLocation() {
        ChartRun run = new ChartRun("abc", "gone_system", 40f, 50f, 1);
        run.recordArrival();
        StarSystemAPI respawn = mock(StarSystemAPI.class);
        SectorEntityToken arrival = mock(SectorEntityToken.class);
        Vector2f respawnCoordinates = new Vector2f(7f, 8f);
        when(sector.getRespawnLocation()).thenReturn(respawn);
        when(sector.getRespawnCoordinates()).thenReturn(respawnCoordinates);
        when(respawn.createToken(respawnCoordinates)).thenReturn(arrival);

        assertSame(arrival, ChartRunActions.returnPoint(sector, run));
    }
}
