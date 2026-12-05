package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.VanillaDefenders;
import exiledsector.charts.content.ChartSpot;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.i18n.Translation;
import exiledsector.items.crafting.ForgeOperation;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierSources;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static exiledsector.charts.anomaly.LiveAnomalyRuns.RUN_ID;
import static exiledsector.charts.anomaly.LiveAnomalyRuns.run;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DerelictForgeTest {

    private static final String BIOME = "storm_belt";
    private static final String BIOME_MODIFIER = "TIMEFLOW_PERCENT_TEST_BIOME";

    private MockSector mockSector;
    private StarSystemAPI system;
    private PlanetAPI star;
    private final List<SectorEntityToken> added = new ArrayList<>();
    private final List<String> addedTypes = new ArrayList<>();
    private final List<String> addedFactions = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        mockSector = new MockSector();
        ForgeProgramsTest.registerShipped();
        system = mock(StarSystemAPI.class);
        star = mock(PlanetAPI.class);
        when(star.getLocation()).thenReturn(new Vector2f());
        when(system.getCenter()).thenReturn(star);
        when(system.getId()).thenReturn("charted space");
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
        when(system.addCustomEntity(anyString(), any(), anyString(), anyString())).thenAnswer(invocation -> {
            SectorEntityToken entity = entity();
            added.add(entity);
            addedTypes.add(invocation.getArgument(2));
            addedFactions.add(invocation.getArgument(3));
            return entity;
        });
    }

    @AfterEach
    void tearDown() {
        ForgePrograms.resetForTests();
        BiomeModifiers.unregisterAll();
        ModifierSources.clear();
        ItemModifiers.clear();
        mockSector.close();
    }

    private static SectorEntityToken entity() {
        Set<String> tags = new HashSet<>();
        CustomCampaignEntityAPI entity = mock(CustomCampaignEntityAPI.class);
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(entity).addTag(anyString());
        when(entity.hasTag(anyString())).thenAnswer(invocation -> tags.contains((String) invocation.getArgument(0)));
        MemoryAPI memory = FakeChartContentEngine.memory();
        when(entity.getMemoryWithoutUpdate()).thenReturn(memory);
        return entity;
    }

    private static void registerBiomeModifier() throws Exception {
        ItemModifiers.register(new JSONArray().put(new JSONObject().put("id", BIOME_MODIFIER).put("affix", "prefix").put("scopes", "hull_item")
                .put("lines", "TIMEFLOW_PERCENT:3:5").put("name", "Chronal")));
        BiomeModifiers.register(new JSONArray().put(new JSONObject().put("modifier", BIOME_MODIFIER).put("biome", BIOME).put("item", "bridge")));
    }

    private static List<ForgeOperation> offered(ChartRun run) {
        return ForgeStates.programs(run, ForgeSite.DERELICT_FORGE).stream().map(ForgePrograms.Program::operation).toList();
    }

    private AnomalyContentSite site(ChartGenContext context, Predicate<ChartSpot> clear) {
        return LiveAnomalyRuns.site(system, "pirates", context, clear);
    }

    private static void generateInto(ChartRun run, AnomalyContentSite site) {
        DerelictForge.INSTANCE.generate(site);
        site.commitStates(run);
    }

    @Test
    void theForgeIsANeutralStationOnAClearOrbitWithItsProgramsAndOneRun() {
        ChartRun run = run();

        generateInto(run, site(ChartGenContext.none(), spot -> true));

        assertEquals(1, added.size());
        assertEquals(DerelictForge.ENTITY_TYPE, addedTypes.get(0));
        assertEquals(Factions.NEUTRAL, addedFactions.get(0));
        SectorEntityToken forge = added.get(0);
        assertTrue(DerelictForge.STATION.holds(forge));
        assertTrue(forge.hasTag(ChartIds.runTag(RUN_ID)));
        verify(forge).setCircularOrbitPointingDown(eq(star), anyFloat(), anyFloat(), anyFloat());
        assertEquals(ForgeRules.BASE_RUNS, ForgeStates.runsLeft(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void theForgeOffersGraftExcisePerfectAndTwiceCorruptionOutsideABiomeSystem() {
        ChartRun run = run();

        generateInto(run, site(ChartGenContext.none(), spot -> true));

        assertEquals(List.of(ForgeOperation.GRAFT, ForgeOperation.EXCISE, ForgeOperation.PERFECT, ForgeOperation.TWICE_CORRUPT), offered(run));
        assertNull(ForgeStates.infusionBiome(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void biomeInfusionReplacesGraftInASystemWhoseRegionHasBiomeModifiers() throws Exception {
        registerBiomeModifier();
        ChartRun run = run();

        generateInto(run, site(ChartGenContext.none().withBiome(BIOME), spot -> true));

        assertEquals(List.of(ForgeOperation.BIOME_INFUSE, ForgeOperation.EXCISE, ForgeOperation.PERFECT, ForgeOperation.TWICE_CORRUPT), offered(run));
        assertEquals(BIOME, ForgeStates.infusionBiome(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void aRegionWithoutBiomeModifiersKeepsGraft() throws Exception {
        registerBiomeModifier();
        ChartRun run = run();

        generateInto(run, site(ChartGenContext.none().withBiome("core_worlds"), spot -> true));

        assertEquals(List.of(ForgeOperation.GRAFT, ForgeOperation.EXCISE, ForgeOperation.PERFECT, ForgeOperation.TWICE_CORRUPT), offered(run));
        assertNull(ForgeStates.infusionBiome(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void theForgeIsPlacedGuardedWithASeedForItsDefenders() {
        ChartRuns.store(run());

        DerelictForge.INSTANCE.generate(site(ChartGenContext.none(), spot -> true));

        MemoryAPI memory = added.get(0).getMemoryWithoutUpdate();
        assertTrue(VanillaDefenders.guarded(added.get(0)));
        assertTrue(memory.get(MemFlags.SALVAGE_SEED) instanceof Long);
    }

    @Test
    void chartLinesAddRunsButNeverPrograms() {
        ChartRun run = run();
        ChartGenContext context = ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_FORGE_RUNS, 2f)));

        generateInto(run, site(context, spot -> true));

        assertEquals(4, ForgeStates.programs(run, ForgeSite.DERELICT_FORGE).size());
        assertEquals(ForgeRules.BASE_RUNS + 2, ForgeStates.runsLeft(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void theForgeLooksFurtherOutWhenTheInnerOrbitsAreTaken() {
        ChartRuns.store(run());
        float blockedRadius = ForgeRules.ORBIT_MIN + ForgeRules.ORBIT_BAND_WIDTH * 2f;

        DerelictForge.INSTANCE.generate(site(ChartGenContext.none(), spot -> spot.position().length() > blockedRadius));

        assertEquals(1, added.size());
    }

    @Test
    void generatingWithoutAClearOrbitFails() {
        assertThrows(IllegalStateException.class, () -> DerelictForge.INSTANCE.generate(site(ChartGenContext.none(), spot -> false)));
    }

    @Test
    void spendingTheLastRunDarkensTheForge() {
        ChartRun run = run();
        ForgeStates.record(ForgeStates.of(run, ForgeSite.DERELICT_FORGE), List.of(ForgePrograms.byId("graft")), 1, null);

        assertTrue(ForgeStates.spendRun(run, ForgeSite.DERELICT_FORGE));
        assertEquals(0, ForgeStates.runsLeft(run, ForgeSite.DERELICT_FORGE));
        assertFalse(ForgeStates.spendRun(run, ForgeSite.DERELICT_FORGE));
        assertEquals(List.of(ForgePrograms.byId("graft")), ForgeStates.programs(run, ForgeSite.DERELICT_FORGE));
    }

    @Test
    void eachControlRoomIsReachedOnce() {
        ChartRun run = run();
        ForgePrograms.Program graft = ForgePrograms.byId("graft");
        ForgePrograms.Program excise = ForgePrograms.byId("excise");

        assertTrue(ForgeStates.reachControlRoom(run, ForgeSite.DERELICT_FORGE, graft));
        assertFalse(ForgeStates.reachControlRoom(run, ForgeSite.DERELICT_FORGE, graft));
        assertTrue(ForgeStates.reachControlRoom(run, ForgeSite.DERELICT_FORGE, excise));
        assertFalse(ForgeStates.reachControlRoom(run, ForgeSite.DERELICT_FORGE, excise));
    }

    @Test
    void everyProgramHasARoute() {
        for (ForgePrograms.Program program : ForgePrograms.all()) {
            assertTrue(Translation.has(ForgeTexts.routeKey(program)), program.id());
        }
    }

    @Test
    void theForgeIsABuiltInAnomaly() {
        assertSame(DerelictForge.INSTANCE, ChartAnomalies.byId(DerelictForge.ANOMALY_ID));
    }
}
