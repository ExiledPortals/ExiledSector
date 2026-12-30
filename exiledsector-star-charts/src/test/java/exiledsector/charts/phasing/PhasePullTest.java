package exiledsector.charts.phasing;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.PlanetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MarketConditionSpecAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.Pair;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PhasePullTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private SettingsAPI settings;
    private MockedStatic<Misc> miscMock;
    private MockedStatic<HypershuntPower> hypershuntMock;
    private MockedStatic<PhaseGateRules> rulesMock;
    private final Map<String, Object> gateMemory = new HashMap<>();
    private PhaseDisplacementGate gate;
    private MarketAPI market;
    private StarSystemAPI system;
    private PlanetAPI star;
    private CustomCampaignEntityAPI phaseGate;
    private final PhaseGateEntityPlugin gatePlugin = new PhaseGateEntityPlugin();
    private final Map<String, Object> phaseGateMemory = new HashMap<>();
    private PlanetAPI arrived;
    private final PhasedPlanetRecord job = new PhasedPlanetRecord("run1", "planet_3", "Charted Space III", "frozen", 140f, null,
            List.of("cold"), "Charted Space", null, List.of(), 6, List.of());

    @BeforeEach
    void setUp() {
        settings = game.settings();
        when(settings.getMarketConditionSpec(anyString())).thenReturn(mock(MarketConditionSpecAPI.class));
        miscMock = Mockito.mockStatic(Misc.class, Mockito.CALLS_REAL_METHODS);
        miscMock.when(() -> Misc.initConditionMarket(any())).thenAnswer(invocation -> null);
        miscMock.when(() -> Misc.fadeAndExpire(any())).thenAnswer(invocation -> null);
        hypershuntMock = Mockito.mockStatic(HypershuntPower.class, Mockito.CALLS_REAL_METHODS);
        hypershuntMock.when(() -> HypershuntPower.reaches(any())).thenReturn(true);
        rulesMock = Mockito.mockStatic(PhaseGateRules.class, Mockito.CALLS_REAL_METHODS);
        rulesMock.when(() -> PhaseGateRules.holdsRequiredGateway(any())).thenReturn(true);

        MemoryAPI memory = PhaseLockTest.mapMemory(gateMemory);
        market = mock(MarketAPI.class);
        when(market.getId()).thenReturn("home");
        when(market.isPlayerOwned()).thenReturn(true);
        when(market.getMemoryWithoutUpdate()).thenReturn(memory);
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarket("home")).thenReturn(market);
        when(game.sector().getEconomy()).thenReturn(economy);
        system = mock(StarSystemAPI.class);
        star = mock(PlanetAPI.class);
        when(star.getRadius()).thenReturn(500f);
        when(star.getContainingLocation()).thenReturn(system);
        when(star.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(system.getStar()).thenReturn(star);
        when(market.getStarSystem()).thenReturn(system);
        gate = mock(PhaseDisplacementGate.class);
        when(gate.getMarket()).thenReturn(market);
        when(gate.isFunctional()).thenReturn(true);
        when(gate.getMaxDeficit(any(String[].class))).thenReturn(deficit(0));

        phaseGate = mock(CustomCampaignEntityAPI.class);
        when(phaseGate.getLocation()).thenReturn(new Vector2f(0f, 2000f));
        when(phaseGate.getCustomPlugin()).thenReturn(gatePlugin);
        when(phaseGate.getCustomEntityType()).thenReturn(PhasePull.GATE_TYPE);
        when(phaseGate.getContainingLocation()).thenReturn(system);
        MemoryAPI phaseGateMemoryApi = PhaseLockTest.mapMemory(phaseGateMemory);
        when(phaseGate.getMemoryWithoutUpdate()).thenReturn(phaseGateMemoryApi);
        when(system.addCustomEntity(anyString(), anyString(), eq(PhasePull.GATE_TYPE), anyString())).thenAnswer(invocation -> {
            when(game.sector().getEntityById(PhasePull.gateId(market))).thenReturn(phaseGate);
            return phaseGate;
        });
        arrived = mock(PlanetAPI.class);
        when(arrived.getMarket()).thenReturn(mock(MarketAPI.class));
        when(arrived.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        when(system.addPlanet(anyString(), any(), anyString(), anyString(), anyFloat(), anyFloat(), anyFloat(), anyFloat())).thenReturn(arrived);
        PhaseGateState.startJob(market, job);
    }

    @AfterEach
    void tearDown() {
        rulesMock.close();
        hypershuntMock.close();
        miscMock.close();
    }

    private static Pair<String, Integer> deficit(int amount) {
        Pair<String, Integer> deficit = new Pair<>();
        deficit.two = amount;
        return deficit;
    }

    @Test
    void aWatchedGatePlaysItsArrivalBeforeThePlanetAppears() {
        when(phaseGate.isInCurrentLocation()).thenReturn(true);
        PhasePull.advance(game.sector(), gate, 100f);

        assertNull(PhasePull.advance(game.sector(), gate, 20f));

        assertTrue(gatePlugin.isArriving());
        assertTrue(PhaseGateState.hasJob(market));
        verify(system, times(0)).addPlanet(anyString(), any(), anyString(), anyString(), anyFloat(), anyFloat(), anyFloat(), anyFloat());

        assertNull(PhasePull.advance(game.sector(), gate, 1f));
        assertSame(arrived, PhasePull.finishArrival(game.sector(), phaseGate));
        assertFalse(PhaseGateState.hasJob(market));
        verify(system, times(0)).removeEntity(phaseGate);
        assertNull(PhasePull.finishArrival(game.sector(), phaseGate));
        verify(system, times(1)).addPlanet(anyString(), any(), anyString(), anyString(), anyFloat(), anyFloat(), anyFloat(), anyFloat());
    }
}
