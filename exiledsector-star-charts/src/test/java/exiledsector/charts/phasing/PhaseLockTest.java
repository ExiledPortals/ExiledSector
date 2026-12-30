package exiledsector.charts.phasing;

import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.PlanetSpecAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI.SurveyLevel;
import com.fs.starfarer.api.campaign.econ.MarketConditionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MarketConditionSpecAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PhaseLockTest {

    private static final String RUN_ID = "run1";
    private static final int TIER = 12;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final Map<String, Object> gateMemory = new HashMap<>();
    private MarketAPI gateMarket;
    private Industry gate;
    private StarSystemAPI chartSystem;
    private PlanetAPI planet;
    private MarketAPI planetMarket;
    private ChartRun run;

    @BeforeEach
    void setUp() {
        gate = mock(Industry.class);
        gateMarket = mock(MarketAPI.class);
        when(gateMarket.isPlayerOwned()).thenReturn(true);
        when(gateMarket.getName()).thenReturn("Home");
        when(gateMarket.hasIndustry(PhaseDisplacementGate.INDUSTRY_ID)).thenReturn(true);
        when(gateMarket.getIndustry(PhaseDisplacementGate.INDUSTRY_ID)).thenReturn(gate);
        MemoryAPI memory = mapMemory(gateMemory);
        when(gateMarket.getMemoryWithoutUpdate()).thenReturn(memory);
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarketsCopy()).thenAnswer(invocation -> new ArrayList<>(List.of(gateMarket)));
        when(game.sector().getEconomy()).thenReturn(economy);

        chartSystem = mock(StarSystemAPI.class);
        when(chartSystem.getId()).thenReturn(ChartIds.systemId(RUN_ID));
        when(chartSystem.getBaseName()).thenReturn("Charted Space");
        planet = chartPlanet("planet_3", SurveyLevel.FULL);
        planetMarket = planet.getMarket();

        run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(TIER, "pirates", "boss", 3, 2, List.of("black_hole")));
        ChartRuns.store(run);
        PhasedPlanetTraitsTest.use(
                new PhasedPlanetTrait("crust", "exiledSector_time_slipped_crust", 1f, Map.of(), Map.of(), Set.of(), Set.of(), Set.of()),
                new PhasedPlanetTrait("throat", "exiledSector_residual_wormhole_throat", 1f, Map.of(), Map.of(), Set.of(), Set.of(), Set.of()),
                new PhasedPlanetTrait("husks", "exiledSector_fabricator_husks", 1f, Map.of(), Map.of(), Set.of(), Set.of(), Set.of()));
    }

    static MemoryAPI mapMemory(Map<String, Object> values) {
        MemoryAPI memory = mock(MemoryAPI.class);
        doAnswer(invocation -> values.put(invocation.getArgument(0), invocation.getArgument(1))).when(memory).set(anyString(), any());
        doAnswer(invocation -> values.remove(invocation.<String>getArgument(0))).when(memory).unset(anyString());
        when(memory.getString(anyString())).thenAnswer(invocation -> values.get(invocation.<String>getArgument(0)) instanceof String text ? text : null);
        when(memory.getFloat(anyString())).thenAnswer(invocation -> values.get(invocation.<String>getArgument(0)) instanceof Number number
                ? number.floatValue() : 0f);
        when(memory.contains(anyString())).thenAnswer(invocation -> values.containsKey(invocation.<String>getArgument(0)));
        when(memory.getBoolean(anyString())).thenAnswer(invocation -> Boolean.TRUE.equals(values.get(invocation.<String>getArgument(0))));
        return memory;
    }

    private PlanetAPI chartPlanet(String id, SurveyLevel surveyLevel) {
        PlanetAPI chartPlanet = mock(PlanetAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSurveyLevel()).thenReturn(surveyLevel);
        List<MarketConditionAPI> conditions = List.of(condition("cold", false), condition("ore_moderate", false),
                condition("population_1", true));
        when(market.getConditions()).thenReturn(conditions);
        PlanetSpecAPI spec = mock(PlanetSpecAPI.class);
        when(spec.getTexture()).thenReturn("graphics/planets/frozen01.jpg");
        when(chartPlanet.getId()).thenReturn(id);
        when(chartPlanet.getName()).thenReturn("Charted Space III");
        when(chartPlanet.getTypeId()).thenReturn("frozen");
        when(chartPlanet.getRadius()).thenReturn(140f);
        when(chartPlanet.getSpec()).thenReturn(spec);
        when(chartPlanet.getMarket()).thenReturn(market);
        when(chartPlanet.getContainingLocation()).thenReturn(chartSystem);
        when(chartPlanet.getStarSystem()).thenReturn(chartSystem);
        return chartPlanet;
    }

    private static MarketConditionAPI condition(String id, boolean decivRemove) {
        MarketConditionAPI condition = mock(MarketConditionAPI.class);
        MarketConditionSpecAPI spec = mock(MarketConditionSpecAPI.class);
        when(spec.isDecivRemove()).thenReturn(decivRemove);
        when(condition.getId()).thenReturn(id);
        when(condition.getSpec()).thenReturn(spec);
        return condition;
    }

    @Test
    void aSeededPlanetHidesItsTraitsUntilSurveyedAndLocksWithThem() {
        String throatId = "exiledSector_residual_wormhole_throat";
        MemoryAPI systemMemory = mapMemory(new HashMap<>());
        when(chartSystem.getMemoryWithoutUpdate()).thenReturn(systemMemory);
        when(chartSystem.getPlanets()).thenReturn(List.of(planet));
        List<MarketConditionAPI> conditions = new ArrayList<>(planetMarket.getConditions());
        when(planetMarket.getConditions()).thenReturn(conditions);
        when(planetMarket.addCondition(anyString())).thenAnswer(invocation -> {
            conditions.add(condition(invocation.getArgument(0), false));
            return invocation.getArgument(0);
        });
        PhasedPlanetTraitsTest.use(new PhasedPlanetTrait("throat", throatId, 0f, Map.of(), Map.of(), Set.of(), Set.of("black_hole"), Set.of()));

        ChartPlanetTraits.seed(chartSystem, run, null);

        MarketConditionAPI throat = conditions.get(conditions.size() - 1);
        assertEquals(throatId, throat.getId());
        verify(throat).setSurveyed(false);
        PhasedPlanetRecord lock = PhaseLock.lock(game.sector(), planet);
        assertNotNull(lock);
        assertEquals(List.of(throatId), lock.traitConditionIds());
        assertEquals(List.of("cold", "ore_moderate"), lock.conditionIds());
    }
}
