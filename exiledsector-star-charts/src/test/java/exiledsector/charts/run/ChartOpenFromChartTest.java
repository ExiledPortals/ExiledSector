package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.magneticstorm.MagneticStorm;
import exiledsector.charts.atlas.ActiveCatalysts;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.TestAtlasData;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.layout.ChartLayoutGenerator;
import exiledsector.charts.layout.ChartLayoutRequest;
import exiledsector.charts.layout.FakeChartLayoutEngine;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.starchart.StarChart;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.items.starchart.StarChartStore;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartOpenFromChartTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SectorAPI sector;
    private ItemStore store;
    private Item firstChart;
    private Item secondChart;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        sector = game.sector();
        LocationAPI hyperspace = mock(LocationAPI.class);
        StarSystemAPI system = mock(StarSystemAPI.class);
        CampaignFleetAPI playerFleet = game.playerFleet();
        when(hyperspace.isHyperspace()).thenReturn(true);
        when(sector.getHyperspace()).thenReturn(hyperspace);
        when(sector.createStarSystem(anyString())).thenReturn(system);
        when(system.getLocation()).thenReturn(new Vector2f());
        when(system.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        when(system.initStar(anyString(), anyString(), anyFloat(), anyFloat())).thenReturn(mock(PlanetAPI.class));
        when(system.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(mock(CustomCampaignEntityAPI.class));
        when(hyperspace.addCustomEntity(anyString(), anyString(), anyString(), anyString())).thenReturn(mock(CustomCampaignEntityAPI.class));
        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(500f, 600f));
        when(system.getStar()).thenReturn(mock(PlanetAPI.class));
        FakeChartLayoutEngine.install(FakeChartLayoutEngine.doingNothing());
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
        store = StarChartStore.get();
        firstChart = store.add(ItemData.rolled(ItemDefinitions.get("star_chart"), 31L, ItemRoll.atTier(9)));
        secondChart = store.add(ItemData.rolled(ItemDefinitions.get("star_chart"), 32L, ItemRoll.atTier(2)));
    }

    @Test
    void openingFromAStoredChartUsesUpExactlyThatChartAndTheRunCarriesIt() {
        assertEquals(ChartRunActions.OpenResult.OPENED, ChartRunActions.openFromStore(sector, 1, new Random(1), store, firstChart));

        assertEquals(1, store.owned().size());
        assertSame(secondChart, store.owned().get(0));
        ChartRun run = ChartRuns.currentOrNull();
        assertNotNull(run);
        assertTrue(run.hasChart());
        assertEquals(9, run.tier());
        assertEquals(firstChart.seed(), run.layoutSeed());
        assertEquals(ChartLayoutGenerator.typeFor(ChartLayoutRequest.forChart((StarChart) firstChart)).name(), run.layoutType());
        StarChart carried = ChartRunEffects.chartOf(run);
        assertEquals(firstChart.definitionId(), carried.definitionId());
        assertEquals(firstChart.explicits(), carried.explicits());
        assertEquals(firstChart.implicits(), carried.implicits());
        assertEquals(9, carried.tier());
    }

    @Test
    void aChartIsKeptWhenTheWormholeCannotOpen() {
        ChartRuns.store(new ChartRun("busy", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
        assertEquals(ChartRunActions.OpenResult.RUN_EXISTS, ChartRunActions.openFromStore(sector, 1, new Random(1), store, firstChart));
        assertEquals(2, store.owned().size());
        ChartRuns.delete("busy");

        when(sector.createStarSystem(anyString())).thenThrow(new IllegalStateException("engine changed"));
        assertEquals(ChartRunActions.OpenResult.FAILED, ChartRunActions.openFromStore(sector, 1, new Random(1), store, firstChart));
        assertEquals(2, store.owned().size());
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void aChartWhoseBossCannotBePlacedIsKeptAndTheHalfBuiltRunIsCleanedUp() {
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing().withEmptyFleets());

        assertEquals(ChartRunActions.OpenResult.FAILED, ChartRunActions.openFromStore(sector, 1, new Random(1), store, firstChart));

        assertEquals(2, store.owned().size());
        assertNull(ChartRuns.currentOrNull());
    }

    @Test
    void anAtlasSystemWhoseBossCannotBePlacedLeavesTheCellUnfailedTheCatalystsUnspentAndTheChartKept() throws Exception {
        TestAtlasData.loadShippedInto(game.settings());
        ChartTables.loadAnomalies();
        AtlasCatalysts.Catalyst stormTerminus = new AtlasCatalysts.Catalyst("test_storm_terminus", MagneticStorm.ANOMALY_ID,
                AtlasCatalysts.Family.TERMINUS, 1f, 1, AtlasCatalysts.Effect.ANOMALY, "");
        TestAtlasData.useCatalysts(stormTerminus);
        game.luna().set(CraftingMaterials.STORE_FIELD_ID, true);
        CraftingMaterials materials = CraftingMaterials.forPlayer(game.cargo());
        materials.add(stormTerminus.itemId(), 2);
        AtlasState state = AtlasState.get(sector);
        state.setCatalystOn(stormTerminus.itemId(), true);
        AtlasGenerator generator = AtlasRuntime.generator(sector);
        AtlasCell cell = generator.lanes(AtlasCell.ORIGIN).stream()
                .filter(lane -> generator.specialAt(lane) == null)
                .filter(lane -> ActiveCatalysts.anomalyIds(ActiveCatalysts.plan(generator, state, lane, materials::count)).contains(MagneticStorm.ANOMALY_ID))
                .findFirst().orElseThrow();
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing().withEmptyFleets());

        assertEquals(ChartRunActions.OpenResult.FAILED, ChartRunActions.openFromAtlas(sector, 1, new Random(1), store, secondChart, cell));

        assertFalse(state.has(cell, AtlasState.FAILED));
        assertFalse(state.has(cell, AtlasState.ANOMALIES_SPENT));
        assertEquals(2, materials.count(stormTerminus.itemId()));
        assertSame(secondChart, store.find(secondChart.id()));
        assertNull(ChartRuns.currentOrNull());

        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
        assertEquals(ChartRunActions.OpenResult.OPENED, ChartRunActions.openFromAtlas(sector, 1, new Random(1), store, secondChart, cell));
        assertEquals(1, materials.count(stormTerminus.itemId()));
    }
    @Test
    void openingFromTheAtlasCreditsTheOpenRunsBossThatFellBeforeTheFleetWipeWhileTheAtlasDialogIsOpen() throws Exception {
        TestAtlasData.loadShippedInto(game.settings());
        ChartTables.loadAnomalies();
        AtlasGenerator generator = AtlasRuntime.generator(sector);
        AtlasCell cell = generator.lanes(AtlasCell.ORIGIN).stream().filter(lane -> generator.specialAt(lane) == null).findFirst().orElseThrow();
        ChartRun previous = new ChartRun("previous", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        previous.recordContent(new ChartContent(7, "hegemony", "boss", ChartBossType.FLEET, 4, 6, List.of(), "flagship"));
        ChartRuns.store(previous);
        CampaignFleetAPI bossFleet = mock(CampaignFleetAPI.class);
        when(bossFleet.getId()).thenReturn("boss");
        FleetDataAPI escortsLeft = mock(FleetDataAPI.class);
        when(escortsLeft.getMembersListCopy()).thenReturn(List.of());
        when(bossFleet.getFleetData()).thenReturn(escortsLeft);
        StarSystemAPI previousSystem = mock(StarSystemAPI.class);
        when(previousSystem.getFleets()).thenReturn(List.of(bossFleet));
        when(sector.getStarSystem(ChartIds.systemId("previous"))).thenReturn(previousSystem);
        InteractionDialogAPI atlasDialog = mock(InteractionDialogAPI.class);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(atlasDialog);

        assertEquals(ChartRunActions.OpenResult.OPENED, ChartRunActions.openFromAtlas(sector, 1, new Random(1), store, secondChart, cell));

        assertTrue(previous.isObjectiveComplete());
    }

    @Test
    void onlyAChartThatIsReallyInTheChartStoreCanBeOpened() {
        Item looseChart = ItemData.rolled(ItemDefinitions.get("star_chart"), 33L, ItemRoll.atTier(2)).preview();

        assertEquals(ChartRunActions.OpenResult.NO_CHART, ChartRunActions.openFromStore(sector, 1, new Random(1), store, looseChart));
        assertEquals(ChartRunActions.OpenResult.NO_CHART, ChartRunActions.openFromStore(sector, 1, new Random(1), new ItemStore(), firstChart));
        assertEquals(ChartRunActions.OpenResult.NO_CHART, ChartRunActions.openFromStore(sector, 1, new Random(1), store, null));
        assertNull(ChartRuns.currentOrNull());
        assertEquals(2, store.owned().size());
    }

    @Test
    void theConsoleOpenPathStillCarriesNoChart() {
        assertEquals(ChartRunActions.OpenResult.OPENED, ChartRunActions.openBesidePlayer(sector, 1, new Random(1), new ChartLayoutRequest(5L, null, 3)));

        ChartRun run = ChartRuns.currentOrNull();
        assertFalse(run.hasChart());
        assertNull(ChartRunEffects.chartOf(run));
        assertEquals(2, store.owned().size());
    }

    @Test
    void theStoredChartsLiveUnderTheirOwnSaveKey() {
        assertSame(store, StarChartStore.get());
        assertSame(store, StarChartStore.ifCreated());
        assertTrue(ItemStore.get().owned().isEmpty());
        assertFalse(ItemStore.get().holdsStarCharts());
    }
}
