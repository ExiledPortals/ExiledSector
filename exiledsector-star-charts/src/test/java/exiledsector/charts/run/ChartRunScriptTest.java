package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.AbilityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import exiledsector.testkit.FakeCampaignUiData;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartRunScriptTest {

    private static final String RUN_ID = "abc";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SectorAPI sector;
    private StarSystemAPI system;
    private LocationAPI hyperspace;
    private CampaignFleetAPI playerFleet;
    private AbilityPlugin transverseJump;
    private CustomCampaignEntityAPI outer;
    private CampaignUIAPI campaignUi;
    private ChartRunScript watchdog;

    @BeforeEach
    void setUp() {
        sector = game.sector();
        system = mock(StarSystemAPI.class);
        hyperspace = mock(LocationAPI.class);
        playerFleet = game.playerFleet();
        transverseJump = mock(AbilityPlugin.class);
        outer = mock(CustomCampaignEntityAPI.class);
        campaignUi = game.campaignUI();
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(sector.getStarSystem(ChartIds.systemId(RUN_ID))).thenReturn(system);
        when(sector.getStarSystems()).thenReturn(List.of(system));
        when(sector.getEntityById(ChartIds.outerWormholeId(RUN_ID))).thenReturn(outer);
        when(outer.getContainingLocation()).thenReturn(hyperspace);
        when(playerFleet.getAbility(Abilities.TRANSVERSE_JUMP)).thenReturn(transverseJump);
        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
        watchdog = new ChartRunScript();
    }

    private ChartRun storeRun(int entries) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, entries);
        ChartRuns.store(run);
        return run;
    }

    private void playerIn(LocationAPI location) {
        when(playerFleet.getContainingLocation()).thenReturn(location);
    }

    @Test
    void runsWhilePausedAndDoesNothingWithoutARun() {
        assertTrue(watchdog.runWhilePaused());
        watchdog.advance(0.1f);

        verify(sector, never()).getPlayerFleet();
    }

    @Test
    void arrivingWithTheLastEntryCollapsesTheOuterWormholeAndBlocksTransverseJump() {
        ChartRun run = storeRun(1);
        playerIn(system);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.INSIDE, run.runState());
        verify(hyperspace).removeEntity(outer);
        verify(transverseJump).forceDisable();
    }

    @Test
    void transverseJumpStaysBlockedEveryFrameInside() {
        storeRun(2);
        playerIn(system);

        watchdog.advance(0f);
        watchdog.advance(0f);
        watchdog.advance(0f);

        verify(transverseJump, times(3)).forceDisable();
    }

    @Test
    void arrivingWithEntriesLeftKeepsTheOuterWormhole() {
        ChartRun run = storeRun(2);
        playerIn(system);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.INSIDE, run.runState());
        verify(hyperspace, never()).removeEntity(any());
    }

    @Test
    void arrivingBurnsTheEntryFuelOnce() {
        ChartRun run = storeRun(2);
        when(game.cargo().getFuel()).thenReturn(5000f);
        playerIn(system);

        watchdog.advance(0.1f);
        watchdog.advance(0.1f);

        verify(game.cargo()).removeFuel(ChartEntryFuel.cost(run));
    }

    @Test
    void nothingChangesWhileThePlayerIsMidJump() {
        ChartRun run = storeRun(1);
        playerIn(system);
        watchdog.advance(0.1f);
        run.requestReturn();
        playerIn(hyperspace);
        when(playerFleet.isInHyperspaceTransition()).thenReturn(true);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.INSIDE, run.runState());
        assertTrue(run.isReturnRequested());
    }

    @Test
    void returningWithEntriesLeftReopensTheRun() {
        ChartRun run = storeRun(2);
        playerIn(system);
        watchdog.advance(0.1f);
        run.requestReturn();
        playerIn(hyperspace);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.OPEN, run.runState());
        assertSame(run, ChartRuns.currentOrNull());
    }

    @Test
    void leavingWithEntriesLeftDropsACourseLaidToSomethingInsideTheSystem() {
        ChartRun run = storeRun(2);
        FakeCampaignUiData uiData = new FakeCampaignUiData();
        CustomCampaignEntityAPI systemPlanet = mock(CustomCampaignEntityAPI.class);
        when(systemPlanet.getContainingLocation()).thenReturn(system);
        uiData.setCourseTarget(systemPlanet);
        when(sector.getUIData()).thenReturn(uiData);
        playerIn(system);
        watchdog.advance(0.1f);
        run.requestReturn();
        playerIn(hyperspace);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.OPEN, run.runState());
        verify(campaignUi).clearLaidInCourse();
        assertNull(uiData.getCourseTarget());
    }

    @Test
    void dyingInsideClosesTheRunOnALaterFrameOnceNoDialogIsShowing() {
        ChartRun run = storeRun(3);
        playerIn(system);
        watchdog.advance(0.1f);
        playerIn(hyperspace);
        when(campaignUi.isShowingDialog()).thenReturn(true);

        watchdog.advance(0.1f);
        assertEquals(ChartRunState.CLOSING, run.runState());
        watchdog.advance(0.1f);
        watchdog.advance(0.1f);
        verify(sector, never()).removeStarSystemNextFrame(any());

        when(campaignUi.isShowingDialog()).thenReturn(false);
        watchdog.advance(0.1f);
        verify(sector, never()).removeStarSystemNextFrame(any());
        advanceUntilClosed();

        verify(sector).removeStarSystemNextFrame(system);
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void aBossWhoseFlagshipFellBeforeThePlayersFleetWasWipedIsCreditedBeforeTheRunCloses() {
        ChartRun run = storeRun(1);
        run.recordContent(new ChartContent(7, "hegemony", "boss", ChartBossType.FLEET, 4, 6, List.of(), "flagship"));
        CampaignFleetAPI bossFleet = mock(CampaignFleetAPI.class);
        when(bossFleet.getId()).thenReturn("boss");
        FleetDataAPI escortsLeft = mock(FleetDataAPI.class);
        when(escortsLeft.getMembersListCopy()).thenReturn(List.of());
        when(bossFleet.getFleetData()).thenReturn(escortsLeft);
        when(system.getFleets()).thenReturn(List.of(bossFleet));
        playerIn(system);
        watchdog.advance(0.1f);
        playerIn(hyperspace);

        advanceUntilClosed();

        assertTrue(run.isObjectiveComplete());
        assertNull(ChartRuns.currentOrNull());
    }
    @Test
    void aCloseWhoseStepFailedKeepsTheRunAndRetriesItAfterAPause() {
        ChartRun run = storeRun(1);
        CampaignFleetAPI systemFleet = mock(CampaignFleetAPI.class);
        doThrow(new IllegalStateException("engine changed")).doNothing().when(systemFleet).despawn(any(), any());
        when(system.getFleets()).thenReturn(List.of(systemFleet));
        playerIn(system);
        watchdog.advance(0.1f);
        playerIn(hyperspace);

        for (int frame = 0; frame < 40 && run.closeRetries() == 0; frame++) {
            watchdog.advance(0.1f);
        }
        assertSame(run, ChartRuns.currentOrNull());
        assertEquals(ChartRunState.CLOSING, run.runState());
        verify(systemFleet, times(1)).despawn(any(), any());

        for (int frame = 0; frame < (int) (ChartRunScript.CLOSE_RETRY_SECONDS / 0.1f) - 2; frame++) {
            watchdog.advance(0.1f);
        }
        verify(systemFleet, times(1)).despawn(any(), any());
        for (int frame = 0; frame < 20 && ChartRuns.currentOrNull() != null; frame++) {
            watchdog.advance(0.1f);
        }

        verify(systemFleet, times(2)).despawn(any(), any());
        assertNull(ChartRuns.currentOrNull());
    }
    @Test
    void anOpenCoreTabOrMenuHoldsTheCloseLikeADialog() {
        ChartRun run = storeRun(3);
        playerIn(system);
        watchdog.advance(0.1f);
        playerIn(hyperspace);
        when(campaignUi.getCurrentCoreTab()).thenReturn(CoreUITabId.MAP);
        watchdog.advance(0.1f);
        watchdog.advance(0.1f);
        watchdog.advance(0.1f);
        when(campaignUi.getCurrentCoreTab()).thenReturn(null);
        when(campaignUi.isShowingMenu()).thenReturn(true);
        watchdog.advance(0.1f);
        watchdog.advance(0.1f);
        verify(sector, never()).removeStarSystemNextFrame(any());
        assertEquals(ChartRunState.CLOSING, run.runState());

        when(campaignUi.isShowingMenu()).thenReturn(false);
        advanceUntilClosed();

        verify(sector).removeStarSystemNextFrame(system);
        assertNull(ChartRuns.currentOrNull());
    }

    private void advanceUntilClosed() {
        for (int frame = 0; frame < 40 && ChartRuns.currentOrNull() != null; frame++) {
            watchdog.advance(0.1f);
        }
    }

    @Test
    void anAbortedReturnClearsTheRequestSoALaterDeathStillCloses() {
        ChartRun run = storeRun(3);
        playerIn(system);
        watchdog.advance(0.1f);
        run.requestReturn();

        watchdog.advance(0.1f);

        assertFalse(run.isReturnRequested());
    }

    @Test
    void aCollapsedRunStartsClosingOnTheSecondFrameAfterward() {
        ChartRun run = storeRun(1);
        run.collapseOuter();

        watchdog.advance(0f);
        verify(sector, never()).removeStarSystemNextFrame(any());
        advanceUntilClosed();

        verify(sector).removeStarSystemNextFrame(system);
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void aClosingRunWaitsWhileThePlayerIsStillInsideTheSystem() {
        ChartRun run = storeRun(1);
        playerIn(system);
        watchdog.advance(0f);
        run.beginClosing();

        watchdog.advance(0f);
        watchdog.advance(0f);

        verify(sector, never()).removeStarSystemNextFrame(any());
        assertSame(run, ChartRuns.currentOrNull());
    }

    @Test
    void aLiveRunWhoseSystemVanishedStartsClosing() {
        ChartRun run = storeRun(1);
        when(sector.getStarSystem(ChartIds.systemId(RUN_ID))).thenReturn(null);

        watchdog.advance(0f);

        assertEquals(ChartRunState.CLOSING, run.runState());
    }

    @Test
    void aTransverseJumpAlreadyChargingIsCancelledInsideTheSystem() {
        storeRun(2);
        playerIn(system);
        when(transverseJump.isActiveOrInProgress()).thenReturn(true);

        watchdog.advance(0f);

        verify(transverseJump).deactivate();
        verify(transverseJump).forceDisable();
    }

    @Test
    void returningToAnOuterWormholeThatVanishedClosesTheRun() {
        ChartRun run = storeRun(2);
        playerIn(system);
        watchdog.advance(0.1f);
        run.requestReturn();
        playerIn(hyperspace);
        when(sector.getEntityById(ChartIds.outerWormholeId(RUN_ID))).thenReturn(null);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.CLOSING, run.runState());
    }

    @Test
    void anEngineFailureIsSwallowed() {
        storeRun(1);
        when(sector.getPlayerFleet()).thenThrow(new IllegalStateException("engine changed"));

        watchdog.advance(0f);
        watchdog.advance(0f);

        assertFalse(watchdog.isDone());
    }
}
