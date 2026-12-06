package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.forge.DerelictForge;
import exiledsector.charts.anomaly.hypershunt.CoronalHypershunt;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GuardedStationTest {

    private static final String RUN_ID = "abc";
    private static final String STATION_TAG = "test_station";
    private static final GuardedStation STATION = new GuardedStation("test_anomaly", "test_entity", STATION_TAG, "test_station_", null, 1L, null);
    private static final long SEED = 42L;
    private static final Vector2f STATION_LOCATION = new Vector2f(300f, 400f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final StarSystemAPI system = mock(StarSystemAPI.class);
    private final AnomalyRun run = new AnomalyRun(new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1), system);
    private final InteractionDialogPlugin dialog = mock(InteractionDialogPlugin.class);
    private FakeChartContentEngine engine;
    private CustomCampaignEntityAPI guardedEntity;
    private MemoryAPI guardedMemory;

    @BeforeEach
    void setUp() {
        engine = FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
        guardedEntity = engine.tagged(mock(CustomCampaignEntityAPI.class));
        guardedMemory = new Memory();
        when(guardedEntity.getMemoryWithoutUpdate()).thenReturn(guardedMemory);
        when(guardedEntity.getContainingLocation()).thenReturn(system);
        when(guardedEntity.getLocation()).thenReturn(new Vector2f(STATION_LOCATION));
        VanillaDefenders.arm(guardedEntity, SEED);
    }

    static Stream<Arguments> guardedStations() {
        return Stream.of(arguments("derelict forge", DerelictForge.STATION), arguments("coronal hypershunt", CoronalHypershunt.STATION));
    }

    private static ChartRun storedRun(GuardedStation station, int tier) {
        ChartRun stored = LiveAnomalyRuns.run(tier, station.anomalyId());
        ChartRuns.store(stored);
        return stored;
    }

    private SectorEntityToken entity(boolean station, String runId, StarSystemAPI location) {
        SectorEntityToken entity = mock(SectorEntityToken.class);
        when(entity.hasTag(STATION_TAG)).thenReturn(station);
        when(entity.hasTag(ChartIds.runTag(runId))).thenReturn(true);
        when(entity.getContainingLocation()).thenReturn(location);
        return entity;
    }

    @Test
    void theDialogOpensOnlyOnThisRunsStation() {
        assertSame(dialog, STATION.dialogFor(run, entity(true, RUN_ID, system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(false, RUN_ID, system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(true, "other", system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(true, RUN_ID, mock(StarSystemAPI.class)), () -> dialog));
        assertNull(STATION.dialogFor(run, null, () -> dialog));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void theGuardsSitInTheStationsMemoryTheWayVanillaDefendersDo(String name, GuardedStation station) {
        CampaignFleetAPI guards = station.musterGuards(guardedEntity, storedRun(station, 4));

        assertSame(guards, guardedMemory.get(ChartIds.VANILLA_DEFENDER_FLEET_MEMORY_KEY));
        assertTrue(guardedMemory.getBoolean(VanillaDefenders.HAS_DEFENDERS_KEY));
        assertEquals(SEED, guardedMemory.get(MemFlags.SALVAGE_SEED));
        verify(guards).setContainingLocation(system);
        assertEquals(STATION_LOCATION, guards.getLocation());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void theGuardsCarryTheChartTierAndTheRun(String name, GuardedStation station) {
        CampaignFleetAPI guards = station.musterGuards(guardedEntity, storedRun(station, 6));

        assertEquals(6, guards.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY));
        assertTrue(guards.getMemoryWithoutUpdate().getBoolean(ChartIds.fleetRunKey(LiveAnomalyRuns.RUN_ID)));
        assertFalse(guards.getMemoryWithoutUpdate().contains(ChartIds.START_DP_MEMORY_KEY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void storedGuardsComeBackPreparedAgainInsteadOfANewFleet(String name, GuardedStation station) {
        ChartRun stored = storedRun(station, 4);
        CampaignFleetAPI first = station.musterGuards(guardedEntity, stored);
        MemoryAPI guardMemory = first.getMemoryWithoutUpdate();
        guardMemory.getKeys().forEach(guardMemory::unset);

        CampaignFleetAPI second = station.musterGuards(guardedEntity, stored);

        assertSame(first, second);
        assertEquals(1, engine.fleets.size());
        assertTrue(guardMemory.getBoolean(ChartIds.fleetRunKey(LiveAnomalyRuns.RUN_ID)));
        assertEquals(4, guardMemory.get(ChartIds.TIER_MEMORY_KEY));
        assertFalse(guardMemory.contains(ChartIds.START_DP_MEMORY_KEY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void theGuardsGrowWithTheTier(String name, GuardedStation station) {
        station.musterGuards(guardedEntity, storedRun(station, ChartTiers.LOWEST_TIER));
        guardedMemory.unset(VanillaDefenders.DEFENDER_FLEET_KEY);
        station.musterGuards(guardedEntity, storedRun(station, ChartTiers.HIGHEST_DROP_TIER));

        assertTrue(engine.fleetParams.get(1).combatPts > engine.fleetParams.get(0).combatPts);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void aBeatenStationHasNoGuards(String name, GuardedStation station) {
        guardedMemory.set(VanillaDefenders.DEFEATED_KEY, true);

        assertFalse(VanillaDefenders.guarded(guardedEntity));
        assertNull(station.musterGuards(guardedEntity, storedRun(station, 4)));
        assertTrue(engine.fleetParams.isEmpty());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardedStations")
    void noRunMeansNoGuards(String name, GuardedStation station) {
        assertNull(station.musterGuards(guardedEntity, null));
        assertTrue(engine.fleetParams.isEmpty());
    }
}
