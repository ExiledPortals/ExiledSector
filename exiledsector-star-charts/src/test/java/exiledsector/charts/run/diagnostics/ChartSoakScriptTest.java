package exiledsector.charts.run.diagnostics;

import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.run.ChartRunScript;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.ChartTables;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.layout.FakeChartLayoutEngine;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChartSoakScriptTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SectorAPI sector;
    private CampaignFleetAPI playerFleet;
    private final List<StarSystemAPI> starSystems = new ArrayList<>();
    private final List<StarSystemAPI> removeNextFrame = new ArrayList<>();
    private final List<String> reports = new ArrayList<>();

    @BeforeEach
    void setUp() {
        sector = game.sector();
        LocationAPI hyperspace = mock(LocationAPI.class);
        when(hyperspace.isHyperspace()).thenReturn(true);
        when(hyperspace.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(mock(CustomCampaignEntityAPI.class));
        playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
        when(playerFleet.getLocation()).thenReturn(new Vector2f());
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(sector.getStarSystems()).thenAnswer(invocation -> new ArrayList<>(starSystems));
        when(sector.createStarSystem(anyString())).thenAnswer(invocation -> newSystem());
        when(sector.getStarSystem(anyString())).thenAnswer(invocation -> starSystems.stream()
                .filter(system -> invocation.getArgument(0).equals(system.getOptionalUniqueId())).findFirst().orElse(null));
        doAnswer(invocation -> removeNextFrame.add(invocation.getArgument(0))).when(sector).removeStarSystemNextFrame(Mockito.any());
        FakeChartLayoutEngine.install(FakeChartLayoutEngine.doingNothing());
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
    }

    private StarSystemAPI newSystem() {
        StarSystemAPI system = mock(StarSystemAPI.class);
        String[] uniqueId = new String[1];
        doAnswer(invocation -> uniqueId[0] = invocation.getArgument(0)).when(system).setOptionalUniqueId(anyString());
        when(system.getOptionalUniqueId()).thenAnswer(invocation -> uniqueId[0]);
        when(system.getLocation()).thenReturn(new Vector2f());
        when(system.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        when(system.initStar(anyString(), anyString(), anyFloat(), anyFloat())).thenReturn(mock(PlanetAPI.class));
        when(system.getStar()).thenReturn(mock(PlanetAPI.class));
        when(system.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(mock(CustomCampaignEntityAPI.class));
        List<SectorEntityToken> added = new ArrayList<>();
        doAnswer(invocation -> added.add(invocation.getArgument(0))).when(system).addEntity(Mockito.any());
        doAnswer(invocation -> added.remove(invocation.<Object>getArgument(0))).when(system).removeEntity(Mockito.any());
        when(system.getFleets()).thenAnswer(invocation -> added.stream().filter(CampaignFleetAPI.class::isInstance)
                .map(CampaignFleetAPI.class::cast).toList());
        when(system.getAllEntities()).thenAnswer(invocation -> new ArrayList<>(added));
        starSystems.add(system);
        return system;
    }

    private void runFrames(ChartSoakScript soak, ChartRunScript watchdog, int frames) {
        for (int frame = 0; frame < frames && !soak.isDone(); frame++) {
            starSystems.removeAll(removeNextFrame);
            removeNextFrame.clear();
            soak.advance(0f);
            watchdog.advance(0f);
        }
    }

    @Test
    void soaksFullContentSystemsAcrossEveryTierAndStillLeavesEveryCountUnchanged() throws Exception {
        ChartTables.loadShipped();
        FakeChartContentEngine content = FakeChartContentEngine.install(new FakeChartContentEngine().offering(-4000f, 0f, 0f, 5000f));
        when(sector.getFaction(anyString())).thenReturn(mock(FactionAPI.class));
        ChartCensus before = ChartCensus.take(sector);
        ChartSoakScript soak = new ChartSoakScript(15, before, reports::add, new Random(11));

        runFrames(soak, new ChartRunScript(), 400);

        assertTrue(reports.get(0).contains("finished, 15 of 15"), reports.get(0));
        assertTrue(reports.get(0).contains("tiers [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15]"), reports.get(0));
        assertTrue(reports.get(0).contains("Unchanged before vs after"), reports.get(0));
        assertTrue(content.fleets.size() > 15);
        assertTrue(content.salvageEntities.size() > 15);
        for (CampaignFleetAPI fleet : content.fleets) {
            verify(fleet).despawn(FleetDespawnReason.PLAYER_FAR_AWAY, null);
        }
    }

    @Test
    void soaksSystemsOpenedFromRolledChartsAndStillLeavesEveryCountUnchanged() throws Exception {
        ChartTables.loadShipped();
        exiledsector.items.starchart.StarChartFixtures.registerShipped();
        FakeChartContentEngine.install(new FakeChartContentEngine().offering(-4000f, 0f, 0f, 5000f));
        when(sector.getFaction(anyString())).thenReturn(mock(FactionAPI.class));
        ChartCensus before = ChartCensus.take(sector);
        ChartSoakScript soak = new ChartSoakScript(16, before, reports::add, new Random(13));

        runFrames(soak, new ChartRunScript(), 400);

        assertTrue(reports.get(0).contains("finished, 16 of 16"), reports.get(0));
        assertTrue(reports.get(0).contains("8 system(s) opened from rolled Star Charts"), reports.get(0));
        assertTrue(reports.get(0).contains("Unchanged before vs after"), reports.get(0));
        assertTrue(starSystems.isEmpty());
        assertNull(ChartRuns.currentOrNull());
        assertTrue(ChartSoakScript.chartForIteration(1, new Random(1)) != null);
        assertNull(ChartSoakScript.chartForIteration(2, new Random(1)));
    }
}
