package exiledsector.charts.anomaly.facility;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static exiledsector.charts.anomaly.LiveAnomalyRuns.RUN_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacilityGuardsTest {

    private static final float GUARD_DEPLOYMENT_POINTS = 30f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        FakeChartContentEngine.install(FakeChartContentEngine.offeringNothing().withShips(GUARD_DEPLOYMENT_POINTS));
    }

    @Test
    void theGuardsDropItemsLikeAnyOtherChartFleet() {
        ChartRun run = LiveAnomalyRuns.run(4);

        CampaignFleetAPI guards = FacilityGuards.create(run, 7L);

        MemoryAPI guardMemory = guards.getMemoryWithoutUpdate();
        assertTrue(ChartFleetLedger.hasLootLedger(guards));
        assertEquals(GUARD_DEPLOYMENT_POINTS, guardMemory.getFloat(ChartIds.START_DP_MEMORY_KEY));
        assertTrue(guardMemory.getBoolean(ChartIds.fleetRunKey(RUN_ID)));
        assertEquals(4, guardMemory.get(ChartIds.TIER_MEMORY_KEY));
    }
}
