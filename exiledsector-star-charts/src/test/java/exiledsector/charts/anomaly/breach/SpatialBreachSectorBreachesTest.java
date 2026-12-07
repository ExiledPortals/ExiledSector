package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.util.Misc;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.anomaly.debris.AnomalousDebris;
import exiledsector.charts.anomaly.excavation.ExcavationSites;
import exiledsector.charts.anomaly.sector.SectorAnomalies;
import exiledsector.charts.anomaly.sector.SectorSystems;
import exiledsector.charts.content.ChartContentGenerator;
import exiledsector.charts.loot.ChartDrops;
import exiledsector.charts.loot.StarChartLootSource;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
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

    @Test
    void hullItemsFoundOrWonInsideASectorBreachWarpAtTheBaseChance() {
        StarSystemAPI system = SectorSystems.eligible("host");

        assertEquals(BreachRules.WARPED_CHANCE, SpatialBreach.warpedChanceIn(system), 1e-6f);
        assertEquals(BreachRules.WARPED_CHANCE, SpatialBreach.battleWarpedChanceIn(system), 1e-6f);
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
    void breachesFormAsFarFromTheCoreAsTheEligibleSystemsAllow() {
        StarSystemAPI near = systemAt("near", 1000f, false);
        StarSystemAPI far = systemAt("far", 9000f, false);
        StarSystemAPI middle = systemAt("middle", 5000f, false);
        List<String> placedRuns = new ArrayList<>();
        SpatialBreachSectorBreaches breaches = new SpatialBreachSectorBreaches(site -> {
            placedRuns.add(site.runId());
            site.track(SectorSystems.taggedEntity(SpatialBreach.CORE_TAG));
        });

        List<StarSystemAPI> hosts = breaches.place(List.of(near, far, middle), 2, new Random(1L));

        assertEquals(List.of(far, middle), hosts);
        assertEquals(List.of(ChartIds.sectorHostId(far), ChartIds.sectorHostId(middle)), placedRuns);
        assertFalse(SectorAnomalyHost.isHost(near));
        assertEquals(1, breaches.featureCount(List.of(SectorSystems.eligible("gated", List.of(),
                List.of(SectorSystems.customEntity(Entities.INACTIVE_GATE))))));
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

    @Test
    void noBreachFormsOnceEveryEligibleSystemWasEnteredOrTheToggleIsOff() {
        StarSystemAPI collapsedIn = systemAt("collapsed", 9500f, true);
        SectorAnomalyHost.addAnomaly(collapsedIn, SpatialBreach.ANOMALY_ID);
        StarSystemAPI entered = systemAt("entered", 9000f, true);
        List<SectorEntityToken> enteredPlaced = placedIn(entered);
        when(game.sector().getStarSystems()).thenReturn(List.of(collapsedIn, entered));

        SpatialBreachSectorBreaches.INSTANCE.collapsed(game.sector(), collapsedIn);

        assertFalse(SectorAnomalyHost.isHost(collapsedIn));
        assertTrue(enteredPlaced.isEmpty());

        StarSystemAPI fresh = systemAt("fresh", 6000f, false);
        List<SectorEntityToken> freshPlaced = placedIn(fresh);
        when(game.sector().getStarSystems()).thenReturn(List.of(collapsedIn, entered, fresh));
        game.luna().set(SectorAnomalies.byId(SpatialBreach.ANOMALY_ID).settingFieldId(), false);
        SectorAnomalies.reloadSettings();

        SpatialBreachSectorBreaches.INSTANCE.collapsed(game.sector(), collapsedIn);

        assertTrue(freshPlaced.isEmpty());
    }

    private static CampaignFleetAPI fleetWithOrders(List<CampaignFleetAPI> fleets) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getAI()).thenReturn(mock(CampaignFleetAIAPI.class));
        fleets.add(fleet);
        return fleet;
    }

    @Test
    void inTheSectorOnlyFleetsHostileToThePlayerChargeAnOpenedBreach() {
        List<CampaignFleetAPI> fleets = new ArrayList<>();
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(system.getFleets()).thenReturn(fleets);
        SectorEntityToken breach = mock(SectorEntityToken.class);
        CampaignFleetAPI player = game.playerFleet();
        CampaignFleetAPI trader = fleetWithOrders(fleets);
        CampaignFleetAPI pirate = fleetWithOrders(fleets);
        when(pirate.isHostileTo(player)).thenReturn(true);

        BreachCharge.rally(system, breach, false, true);

        verify(trader, never()).addAssignmentAtStart(any(), any(), anyFloat(), anyString(), any());
        verify(pirate).addAssignmentAtStart(eq(FleetAssignment.ATTACK_LOCATION), eq(breach), eq(ChartContentGenerator.ASSIGNMENT_DAYS), anyString(), any());

        BreachCharge.rally(system, breach, false, false);

        verify(trader).addAssignmentAtStart(eq(FleetAssignment.ATTACK_LOCATION), eq(breach), eq(ChartContentGenerator.ASSIGNMENT_DAYS), anyString(), any());
    }

    @Test
    void sectorBreachCachesCarryTheAnomalyTagAndHoldNoChartDrops() {
        SectorEntityToken terrainEntity = SectorSystems.taggedEntity();
        BreachTerrainPlugin sectorBreach = new BreachTerrainPlugin();
        sectorBreach.init(SpatialBreach.TERRAIN_ID, terrainEntity, new BreachTerrainPlugin.Params(ChartIds.sectorHostId(SectorSystems.eligible("rim")), 1, GROWTH,
                List.of(), 1f, 9L, BreachTuning.NONE));
        BreachTerrainPlugin chartBreach = new BreachTerrainPlugin();
        chartBreach.init(SpatialBreach.TERRAIN_ID, terrainEntity, new BreachTerrainPlugin.Params("run1", 1, GROWTH, List.of(), 1f, 9L, BreachTuning.NONE));
        SectorEntityToken sectorCache = SectorSystems.taggedEntity(ChartIds.SECTOR_ANOMALY_TAG);
        when(sectorCache.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        SectorEntityToken chartCache = SectorSystems.taggedEntity(ChartIds.ENTITY_TAG);
        when(chartCache.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));

        sectorBreach.markCache(sectorCache);
        chartBreach.markCache(chartCache);

        assertTrue(sectorCache.hasTag(SectorAnomalyHost.anomalyTag(SpatialBreach.ANOMALY_ID)));
        assertFalse(chartCache.hasTag(SectorAnomalyHost.anomalyTag(SpatialBreach.ANOMALY_ID)));
        ChartDrops.Rolled rolled = new ChartDrops.Rolled(List.of(), Map.of("cipher", 1), Map.of());
        try (MockedStatic<ChartDrops> drops = mockStatic(ChartDrops.class); MockedStatic<Misc> misc = mockStatic(Misc.class)) {
            drops.when(() -> ChartDrops.forSalvage(any(), any(), any())).thenReturn(rolled);
            misc.when(() -> Misc.getSalvageSeed(any())).thenReturn(1L);

            assertSame(ChartDrops.Rolled.NONE, StarChartLootSource.salvageLoot(game.sector(), sectorCache));
            assertSame(rolled, StarChartLootSource.salvageLoot(game.sector(), chartCache));
        }
    }
}
