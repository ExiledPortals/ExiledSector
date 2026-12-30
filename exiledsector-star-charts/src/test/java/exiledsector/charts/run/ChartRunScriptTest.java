package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.AbilityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import exiledsector.charts.ChartIds;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
    void arrivingWithTheLastEntryCollapsesTheOuterWormholeAndBlocksTransverseJump() {
        ChartRun run = storeRun(1);
        playerIn(system);

        watchdog.advance(0.1f);

        assertEquals(ChartRunState.INSIDE, run.runState());
        verify(hyperspace).removeEntity(outer);
        verify(transverseJump).forceDisable();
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

    private void advanceUntilClosed() {
        for (int frame = 0; frame < 40 && ChartRuns.currentOrNull() != null; frame++) {
            watchdog.advance(0.1f);
        }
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
}
