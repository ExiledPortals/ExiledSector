package exiledsector.charts;

import com.fs.starfarer.api.Global;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartsDomainTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void switchedOffStarChartsStopOnceNoRunIsOpen() {
        StarChartSettings.setEnabledForTests(false);

        assertFalse(new StarChartsDomain().enabled());
    }

    @Test
    void switchedOffStarChartsStayOnWhileARunIsOpenSoItPlaysOut() {
        StarChartSettings.setEnabledForTests(false);
        ChartRuns.store(new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 100f, 200f, 1));

        assertTrue(new StarChartsDomain().enabled());
    }

    @Test
    void switchedOffStarChartsStopInTheMainMenu() {
        StarChartSettings.setEnabledForTests(false);
        game.global().when(Global::getSector).thenReturn(null);

        assertFalse(new StarChartsDomain().enabled());
    }
}
