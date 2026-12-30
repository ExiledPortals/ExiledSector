package exiledsector.charts.run;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.charts.ChartIds;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartRunTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ChartRun run(int entries) {
        return new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 100f, 200f, entries);
    }

    @Test
    void anomalyStateIsKeptAsTextOnTheRunAndSurvivesASave() {
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);

        run.recordAnomalyState("relay_network.nav_buoy", "5");
        run.recordAnomalyState("relay_network.comm_relay", "2");
        run.recordAnomalyState("bad;key", "1");
        run.recordAnomalyState("relay_network.sensor_array", "a;b");
        ChartRun loaded = TestSaves.roundTrip(TestSaves.plain(), run);

        assertEquals("5", loaded.anomalyState("relay_network.nav_buoy"));
        assertEquals("2", loaded.anomalyState("relay_network.comm_relay"));
        assertNull(loaded.anomalyState("bad;key"));
        assertNull(loaded.anomalyState("relay_network.sensor_array"));
        loaded.recordAnomalyState("relay_network.nav_buoy", null);
        assertNull(loaded.anomalyState("relay_network.nav_buoy"));
        assertEquals("2", loaded.anomalyState("relay_network.comm_relay"));
    }

    @Test
    void savedAnomalyStateTextReadsAndWritesUnchanged() {
        XStream xstream = TestSaves.plain();
        ChartRun run = new ChartRun("abc", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordAnomalyState("relay_network.nav_buoy", "5");
        run.recordAnomalyState("relay_network.comm_relay", "2");
        String saved = xstream.toXML(run);
        assertTrue(saved.contains("<anomalyStates>relay_network.nav_buoy=5;relay_network.comm_relay=2</anomalyStates>"), saved);

        ChartRun loaded = (ChartRun) xstream.fromXML(saved.replace("relay_network.nav_buoy=5;relay_network.comm_relay=2",
                "b=x=y;;a=;=c;d"));
        assertEquals("x=y", loaded.anomalyState("b"));
        assertEquals("", loaded.anomalyState("a"));
        assertNull(loaded.anomalyState("d"));
        loaded.recordAnomalyState("e", "1");
        assertTrue(xstream.toXML(loaded).contains("<anomalyStates>b=x=y;a=;e=1</anomalyStates>"));
    }
}
