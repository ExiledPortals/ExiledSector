package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.anomaly.excavation.ExcavationSites;
import exiledsector.charts.anomaly.sector.SectorAnomalies;
import exiledsector.charts.anomaly.sector.SectorSystems;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SpatialBreachSectorBreachesTest {

    private static final BreachRules.Growth GROWTH = new BreachRules.Growth(2000f, 60f, 60f, 0f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        when(game.sector().getSeedString()).thenReturn("seed");
        for (String anomalyId : List.of(ExcavationSites.ANOMALY_ID, AnomalousDebris.ANOMALY_ID, SpatialBreach.ANOMALY_ID)) {
            game.luna().set(SectorAnomalies.byId(anomalyId).settingFieldId(), true);
        }
        SectorAnomalies.reloadSettings();
    }

    private static StarSystemAPI systemAt(String systemId, float distanceFromCore, boolean entered) {
        StarSystemAPI system = SectorSystems.eligible(systemId);
        when(system.getLocation()).thenReturn(new Vector2f(distanceFromCore, 0f));
        when(system.isEnteredByPlayer()).thenReturn(entered);
        return system;
    }

    private static CustomCampaignEntityAPI taggedCore() {
        CustomCampaignEntityAPI core = mock(CustomCampaignEntityAPI.class);
        Set<String> tags = new LinkedHashSet<>();
        when(core.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(core).addTag(anyString());
        return core;
    }

    private static List<SectorEntityToken> placedIn(StarSystemAPI system) {
        List<SectorEntityToken> placed = new ArrayList<>();
        when(system.addTerrain(anyString(), any())).thenAnswer(invocation -> {
            SectorEntityToken terrain = SectorSystems.taggedEntity();
            placed.add(terrain);
            return terrain;
        });
        when(system.addCustomEntity(any(), any(), any(), any())).thenAnswer(invocation -> {
            CustomCampaignEntityAPI core = taggedCore();
            placed.add(core);
            return core;
        });
        return placed;
    }

    @Test
    void aCollapsedSectorBreachFormsAgainInTheFarthestUnenteredSystemThatHoldsNoBreach() {
        StarSystemAPI collapsedIn = systemAt("collapsed", 9500f, true);
        SectorAnomalyHost.addAnomaly(collapsedIn, SpatialBreach.ANOMALY_ID);
        StarSystemAPI entered = systemAt("entered", 9000f, true);
        StarSystemAPI holding = systemAt("holding", 8000f, false);
        SectorAnomalyHost.addAnomaly(holding, SpatialBreach.ANOMALY_ID);
        StarSystemAPI fresh = systemAt("fresh", 6000f, false);
        StarSystemAPI near = systemAt("near", 1000f, false);
        List<SectorEntityToken> freshPlaced = placedIn(fresh);
        List<SectorEntityToken> nearPlaced = placedIn(near);
        when(game.sector().getStarSystems()).thenReturn(List.of(collapsedIn, entered, holding, fresh, near));
        SectorEntityToken terrainEntity = SectorSystems.taggedEntity();
        when(terrainEntity.getLocation()).thenReturn(new Vector2f());
        when(terrainEntity.getContainingLocation()).thenReturn(collapsedIn);
        BreachTerrainPlugin breach = new BreachTerrainPlugin();
        breach.init(SpatialBreach.TERRAIN_ID, terrainEntity, new BreachTerrainPlugin.Params(ChartIds.sectorHostId(collapsedIn), 1, GROWTH, List.of(), 1f, 9L, BreachTuning.NONE));

        breach.elapse(GROWTH.openSeconds() + GROWTH.collapseSeconds());

        assertTrue(breach.isClosed());
        verify(collapsedIn).removeEntity(terrainEntity);
        assertFalse(SectorAnomalyHost.hosts(collapsedIn, SpatialBreach.ANOMALY_ID));
        assertTrue(SectorAnomalyHost.hosts(fresh, SpatialBreach.ANOMALY_ID));
        assertEquals(2, freshPlaced.size());
        assertTrue(freshPlaced.stream().allMatch(entity -> entity.hasTag(SectorAnomalyHost.anomalyTag(SpatialBreach.ANOMALY_ID))));
        assertTrue(nearPlaced.isEmpty());
        assertFalse(SectorAnomalyHost.isHost(entered));
        assertFalse(SectorAnomalyHost.isHost(near));
    }
}
