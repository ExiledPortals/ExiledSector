package exiledsector.charts.anomaly.hypershunt;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec.DropData;
import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.VanillaDefenders;
import exiledsector.charts.content.ChartContentGenerator;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static exiledsector.charts.anomaly.LiveAnomalyRuns.RUN_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HypershuntGuardsTest {

    private static final long SEED = 42L;

    private MockSector mockSector;
    private FakeChartContentEngine engine;
    private StarSystemAPI system;
    private CustomCampaignEntityAPI hypershunt;
    private MemoryAPI hypershuntMemory;

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        MemoryAPI globalMemory = FakeChartContentEngine.memory();
        when(mockSector.sector.getMemoryWithoutUpdate()).thenReturn(globalMemory);
        engine = FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
        system = mock(StarSystemAPI.class);
        hypershunt = engine.tagged(mock(CustomCampaignEntityAPI.class));
        hypershuntMemory = FakeChartContentEngine.memory();
        when(hypershunt.getMemoryWithoutUpdate()).thenReturn(hypershuntMemory);
        when(hypershunt.getContainingLocation()).thenReturn(system);
        when(hypershunt.getLocation()).thenReturn(new Vector2f(300f, 400f));
        VanillaDefenders.arm(hypershunt, SEED);
    }

    @AfterEach
    void tearDown() {
        ChartContentGenerator.resetForTests();
        mockSector.close();
    }

    private static ChartRun run(int tier) {
        ChartRun run = LiveAnomalyRuns.run(tier, CoronalHypershunt.ANOMALY_ID);
        ChartRuns.store(run);
        return run;
    }

    @Test
    void theGuardsAreAnOfficeredOmegaFleetNeverWeakerThanVanillasDefenders() {
        CoronalHypershunt.STATION.musterGuards(hypershunt, run(1));

        assertEquals(1, engine.fleetParams.size());
        FleetParamsV3 params = engine.fleetParams.get(0);
        assertEquals(Factions.OMEGA, params.factionId);
        assertTrue(params.withOfficers);
        assertTrue(params.combatPts >= HypershuntGuards.VANILLA_DEFENDER_POINTS);
    }

    @Test
    void theGuardsGrowWithTheTier() {
        CoronalHypershunt.STATION.musterGuards(hypershunt, run(1));
        hypershuntMemory.unset(VanillaDefenders.DEFENDER_FLEET_KEY);
        CoronalHypershunt.STATION.musterGuards(hypershunt, run(15));

        assertTrue(engine.fleetParams.get(1).combatPts > engine.fleetParams.get(0).combatPts);
    }

    @Test
    void theGuardsDropOmegaWeaponsAndCarryTheRun() {
        CampaignFleetAPI guards = CoronalHypershunt.STATION.musterGuards(hypershunt, run(6));

        ArgumentCaptor<DropData> drops = ArgumentCaptor.forClass(DropData.class);
        verify(guards, atLeastOnce()).addDropRandom(drops.capture());
        List<String> groups = drops.getAllValues().stream().map(drop -> drop.group).toList();
        assertTrue(groups.containsAll(List.of("omega_weapons_small", "omega_weapons_medium")), groups.toString());
        assertEquals(6, guards.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY));
        assertTrue(guards.getMemoryWithoutUpdate().getBoolean(ChartIds.fleetRunKey(RUN_ID)));
    }

    @Test
    void theGuardsSitInTheHypershuntsMemoryTheWayVanillaDefendersDo() {
        CampaignFleetAPI guards = CoronalHypershunt.STATION.musterGuards(hypershunt, run(4));

        assertSame(guards, hypershuntMemory.get(ChartIds.VANILLA_DEFENDER_FLEET_MEMORY_KEY));
        assertTrue(hypershuntMemory.getBoolean(VanillaDefenders.HAS_DEFENDERS_KEY));
        assertEquals(SEED, hypershuntMemory.get(MemFlags.SALVAGE_SEED));
        verify(guards).setContainingLocation(system);
        assertEquals(new Vector2f(300f, 400f), guards.getLocation());
    }

    @Test
    void storedGuardsComeBackInsteadOfANewFleet() {
        ChartRun run = run(4);
        CampaignFleetAPI first = CoronalHypershunt.STATION.musterGuards(hypershunt, run);

        assertSame(first, CoronalHypershunt.STATION.musterGuards(hypershunt, run));
        assertEquals(1, engine.fleets.size());
    }

    @Test
    void keptGuardsArePreparedAgainAndLeaveTheirLootLedgerToTheHypershunt() {
        ChartRun run = run(4);
        CampaignFleetAPI guards = CoronalHypershunt.STATION.musterGuards(hypershunt, run);
        assertFalse(guards.getMemoryWithoutUpdate().contains(ChartIds.START_DP_MEMORY_KEY));
        MemoryAPI guardMemory = guards.getMemoryWithoutUpdate();
        guardMemory.getKeys().forEach(guardMemory::unset);

        assertSame(guards, CoronalHypershunt.STATION.musterGuards(hypershunt, run));

        assertTrue(guardMemory.getBoolean(ChartIds.fleetRunKey(RUN_ID)));
        assertEquals(4, guardMemory.get(ChartIds.TIER_MEMORY_KEY));
        assertFalse(guardMemory.contains(ChartIds.START_DP_MEMORY_KEY));
    }

    @Test
    void aBeatenHypershuntHasNoGuards() {
        hypershuntMemory.set(VanillaDefenders.DEFEATED_KEY, true);

        assertFalse(VanillaDefenders.guarded(hypershunt));
        assertNull(CoronalHypershunt.STATION.musterGuards(hypershunt, run(4)));
        assertNull(CoronalHypershunt.STATION.musterGuards(hypershunt, null));
        assertTrue(engine.fleetParams.isEmpty());
    }
}
