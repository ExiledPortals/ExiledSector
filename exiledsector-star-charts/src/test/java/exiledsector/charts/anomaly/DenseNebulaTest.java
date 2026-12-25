package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.anomaly.settlingdust.SettlingDust;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import exiledsector.ui.atlas.AtlasNodeText;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DenseNebulaTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static void winBattles(StarSystemAPI system, int battles) {
        for (int i = 0; i < battles; i++) {
            ChartAnomalies.battleWon(system);
        }
    }

    @Test
    void battlesOutsideTheNebulaOrInAnotherAnomalysSystemAddNoDust() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(StellarFlares.ANOMALY_ID);
        ChartRun run = ChartRuns.currentOrNull();

        winBattles(system, 2);
        winBattles(mock(StarSystemAPI.class), 2);

        assertEquals(0, SettlingDust.stacks(run));
        assertEquals(0f, ChartAnomalies.bossStarChartPercent(run));
    }

    @Test
    void theDustLivesOnlyInItsRun() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(DenseNebula.ANOMALY_ID);
        winBattles(system, 2);

        LiveAnomalyRuns.systemWith(DenseNebula.ANOMALY_ID);

        assertEquals(0, SettlingDust.stacks(ChartRuns.currentOrNull()));
    }

    @Test
    void theIntelAndTheAtlasShowTheDust() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(DenseNebula.ANOMALY_ID);
        winBattles(system, 2);

        String intel = SettlingDust.intelText(ChartRuns.currentOrNull());
        String body = AtlasNodeText.anomalyBody(DenseNebula.ANOMALY_ID).plain();

        assertTrue(intel.contains("2 of " + SettlingDust.BASE_MAX_STACKS) && intel.contains(Math.round(2 * SettlingDust.STAR_CHART_PERCENT_PER_STACK) + "%"), intel);
        assertTrue(body.contains("Settling Dust") && body.contains("up to " + SettlingDust.BASE_MAX_STACKS), body);
    }
}
