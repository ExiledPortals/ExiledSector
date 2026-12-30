package exiledsector.charts;

import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartsDomainTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void switchedOffStarChartsStayOnWhileARunIsOpenSoItPlaysOut() {
        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        ChartRuns.store(new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 100f, 200f, 1));

        assertTrue(new StarChartsDomain().enabled());
    }
}
