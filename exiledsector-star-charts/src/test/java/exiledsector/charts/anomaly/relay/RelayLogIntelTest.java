package exiledsector.charts.anomaly.relay;

import com.fs.starfarer.api.campaign.comm.IntelInfoPlugin;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import exiledsector.charts.atlas.AtlasAnomalyRecord;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class RelayLogIntelTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final List<IntelInfoPlugin> added = new ArrayList<>();
    private IntelManagerAPI intelManager;

    @BeforeEach
    void setUp() {
        intelManager = game.intelManager();
        when(intelManager.getIntel(RelayLogIntel.class)).thenAnswer(invocation -> added);
        doAnswer(invocation -> added.add(invocation.getArgument(0))).when(intelManager).addIntel(any(IntelInfoPlugin.class), eq(false));
    }

    @Test
    void aRelayWokenOutsideItsDialogAddsOneLogIntelPerRunWithANotification() {
        ChartRun run = ChartRelaysTest.liveRelayRun();

        RelayLogIntel first = RelayLogIntel.report(game.sector(), run);
        RelayLogIntel second = RelayLogIntel.report(game.sector(), run);

        assertSame(first, second);
        assertTrue(first.belongsToRun(run.runId()));
        verify(intelManager, times(1)).addIntel(any(IntelInfoPlugin.class), eq(false));
    }

    @Test
    void theIntelListsTheLogOfEveryAwakeRelayForTheStage() {
        ChartRun run = ChartRelaysTest.liveRelayRun();
        RelayStates.add(run, RelaySlot.of(RelayKind.SENSOR_ARRAY), RelayStates.WOKEN);
        RelayStates.add(run, RelaySlot.of(RelayKind.NAV_BUOY), RelayStates.WOKEN);
        AtlasAnomalyRecord.Chain last = new AtlasAnomalyRecord.Chain(3, 3, null);

        List<RelayLogIntel.Entry> entries = RelayLogIntel.entries(run, last);

        assertEquals(List.of("Domain-era Nav Buoy", "Domain-era Sensor Array"), entries.stream().map(RelayLogIntel.Entry::relayName).toList());
        assertTrue(entries.get(1).log().contains("aboard the flagship"), entries.get(1).log());
    }
}
