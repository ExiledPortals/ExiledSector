package exiledsector.charts.run.cleanup;

import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.IntelDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.enc.StrandedGiveTJScript;
import com.fs.starfarer.api.impl.campaign.intel.misc.SalvorsTallyIntel;
import exiledsector.charts.FakeCampaignUiData;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.objective.ChartObjectives;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartRunCloserTest {

    private static final String RUN_ID = "abc";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SectorAPI sector;
    private StarSystemAPI system;
    private StarSystemAPI realSystem;
    private LocationAPI hyperspace;
    private CampaignFleetAPI playerFleet;
    private CampaignFleetAPI systemFleet;
    private PlanetAPI star;
    private CustomCampaignEntityAPI inner;
    private CustomCampaignEntityAPI outer;
    private CampaignUIAPI campaignUi;
    private IntelManagerAPI intelManager;
    private IntelInfoPlugin systemIntel;
    private IntelInfoPlugin otherIntel;
    private FakeCampaignUiData uiData;
    private MemoryAPI globalMemory;
    private ChartRun run;

    @BeforeEach
    void setUp() {
        sector = game.sector();

        system = mock(StarSystemAPI.class);
        realSystem = mock(StarSystemAPI.class);
        hyperspace = mock(LocationAPI.class);
        playerFleet = game.playerFleet();
        systemFleet = mock(CampaignFleetAPI.class);
        star = mock(PlanetAPI.class);
        inner = mock(CustomCampaignEntityAPI.class);
        outer = mock(CustomCampaignEntityAPI.class);
        campaignUi = game.campaignUI();
        intelManager = game.intelManager();
        systemIntel = mock(IntelInfoPlugin.class);
        otherIntel = mock(IntelInfoPlugin.class);
        uiData = new FakeCampaignUiData();
        globalMemory = mock(MemoryAPI.class);

        when(sector.getStarSystem(ChartIds.systemId(RUN_ID))).thenReturn(system);
        when(sector.getStarSystems()).thenReturn(List.of(realSystem, system));
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(sector.getUIData()).thenReturn(uiData);
        when(sector.hasScript(StrandedGiveTJScript.class)).thenReturn(true);
        when(sector.getMemoryWithoutUpdate()).thenReturn(globalMemory);
        when(sector.getEntityById(ChartIds.outerWormholeId(RUN_ID))).thenReturn(outer);

        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
        when(playerFleet.getInteractionTarget()).thenReturn(inner);
        when(star.getContainingLocation()).thenReturn(system);
        when(inner.getContainingLocation()).thenReturn(system);
        when(systemFleet.getContainingLocation()).thenReturn(system);
        when(outer.getContainingLocation()).thenReturn(hyperspace);
        when(outer.hasTag(ChartIds.runTag(RUN_ID))).thenReturn(true);
        when(system.getFleets()).thenReturn(List.of(systemFleet));
        when(system.getAllEntities()).thenReturn(List.of(star, inner, systemFleet));
        when(hyperspace.getEntitiesWithTag(ChartIds.runTag(RUN_ID))).thenReturn(List.of(outer));
        when(intelManager.getIntel()).thenReturn(List.of(systemIntel, otherIntel));
        when(systemIntel.getMapLocation(null)).thenReturn(star);
        when(otherIntel.getMapLocation(null)).thenReturn(mock(SectorEntityToken.class));
        uiData.setCampaignMapLocation(system);
        uiData.setCourseTarget(inner);

        run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        ChartRuns.store(run);
    }

    @Test
    void closesInThePlannedOrder() {
        int failures = ChartRunCloser.close(sector, run);

        assertEquals(0, failures);
        InOrder order = inOrder(playerFleet, campaignUi, sector, systemFleet, intelManager, system, hyperspace);
        order.verify(playerFleet).setInteractionTarget(null);
        order.verify(campaignUi).clearLaidInCourse();
        order.verify(sector).removeScriptsOfClass(StrandedGiveTJScript.class);
        order.verify(sector).addScript(any(StrandedGiveTJScript.class));
        order.verify(systemFleet).despawn(FleetDespawnReason.PLAYER_FAR_AWAY, null);
        order.verify(intelManager).removeIntel(systemIntel);
        order.verify(system).removeEntity(star);
        order.verify(system).removeEntity(inner);
        order.verify(hyperspace).removeEntity(outer);
        order.verify(sector).removeStarSystemNextFrame(system);
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void movesTheRespawnLocationOutOfTheSystem() {
        when(sector.getRespawnLocation()).thenReturn(system);

        ChartRunCloser.close(sector, run);

        verify(sector).setRespawnLocation(hyperspace);
    }

    @Test
    void neverRemovesThePlayerFleet() {
        when(system.getFleets()).thenReturn(List.of(systemFleet, playerFleet));
        when(system.getAllEntities()).thenReturn(List.of(star, playerFleet));

        ChartRunCloser.close(sector, run);

        verify(playerFleet, never()).despawn(any(), any());
        verify(system, never()).removeEntity(playerFleet);
    }

    @Test
    void closingTwiceIsHarmless() {
        assertEquals(0, ChartRunCloser.close(sector, run));
        assertEquals(0, ChartRunCloser.close(sector, run));
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void aFailingStepDoesNotStopTheRest() {
        when(sector.getUIData()).thenThrow(new IllegalStateException("engine changed"));
        when(sector.getIntelManager()).thenThrow(new NoSuchMethodError("engine changed"));

        int failures = ChartRunCloser.close(sector, run);

        assertTrue(failures >= 2, "failed steps " + failures);
        verify(systemFleet).despawn(FleetDespawnReason.PLAYER_FAR_AWAY, null);
        verify(system).removeEntity(star);
        verify(sector).removeStarSystemNextFrame(system);
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void theIntelTabForgetsASelectedIntelOfTheRunSoTheSaveDoesNotKeepIt() {
        IntelDataAPI intelTab = mock(IntelDataAPI.class);
        when(sector.getIntel()).thenReturn(intelTab);
        SalvorsTallyIntel systemTally = mock(SalvorsTallyIntel.class);
        when(systemTally.getSystem()).thenReturn(system);
        when(intelTab.getSelectedIntel()).thenReturn(systemTally);

        ChartRunCloser.close(sector, run);

        verify(intelTab).setSelectedIntel(null);
    }

    @Test
    void contentFleetsAreDespawnedWhileTheRunIsClosingSoTheirDefeatNeverCounts() {
        run.recordContent(new ChartContent(3, "pirates", "boss", 1, 0));
        when(systemFleet.getId()).thenReturn("boss");
        when(systemFleet.hasTag(ChartIds.runTag(RUN_ID))).thenReturn(true);
        Mockito.doAnswer(invocation -> {
            ChartObjectives.fleetGone(sector, systemFleet, FleetDespawnReason.DESTROYED_BY_BATTLE, null);
            return null;
        }).when(systemFleet).despawn(any(), any());
        run.beginClosing();

        ChartRunCloser.close(sector, run);

        assertFalse(run.isObjectiveComplete());
    }
}
