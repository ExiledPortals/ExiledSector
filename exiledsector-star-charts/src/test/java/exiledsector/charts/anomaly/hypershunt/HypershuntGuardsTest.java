package exiledsector.charts.anomaly.hypershunt;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec.DropData;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.VanillaDefenders;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HypershuntGuardsTest {

    private static final long SEED = 42L;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private FakeChartContentEngine engine;
    private StarSystemAPI system;
    private CustomCampaignEntityAPI hypershunt;
    private MemoryAPI hypershuntMemory;

    @BeforeEach
    void setUp() {
        engine = FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing());
        system = mock(StarSystemAPI.class);
        hypershunt = engine.tagged(mock(CustomCampaignEntityAPI.class));
        hypershuntMemory = new Memory();
        when(hypershunt.getMemoryWithoutUpdate()).thenReturn(hypershuntMemory);
        when(hypershunt.getContainingLocation()).thenReturn(system);
        when(hypershunt.getLocation()).thenReturn(new Vector2f(300f, 400f));
        VanillaDefenders.arm(hypershunt, SEED);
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
    void theGuardsDropOmegaWeapons() {
        CampaignFleetAPI guards = CoronalHypershunt.STATION.musterGuards(hypershunt, run(6));

        ArgumentCaptor<DropData> drops = ArgumentCaptor.forClass(DropData.class);
        verify(guards, atLeastOnce()).addDropRandom(drops.capture());
        List<String> groups = drops.getAllValues().stream().map(drop -> drop.group).toList();
        assertTrue(groups.containsAll(List.of("omega_weapons_small", "omega_weapons_medium")), groups.toString());
    }
}
