package exiledsector.charts.anomaly;

import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GuardedStationTest {

    private static final String RUN_ID = "abc";
    private static final String STATION_TAG = "test_station";
    private static final GuardedStation STATION = new GuardedStation("test_anomaly", "test_entity", STATION_TAG, "test_station_", null, 1L, null);

    private final StarSystemAPI system = mock(StarSystemAPI.class);
    private final AnomalyRun run = new AnomalyRun(new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1), system);
    private final InteractionDialogPlugin dialog = mock(InteractionDialogPlugin.class);

    private SectorEntityToken entity(boolean station, String runId, StarSystemAPI location) {
        SectorEntityToken entity = mock(SectorEntityToken.class);
        when(entity.hasTag(STATION_TAG)).thenReturn(station);
        when(entity.hasTag(ChartIds.runTag(runId))).thenReturn(true);
        when(entity.getContainingLocation()).thenReturn(location);
        return entity;
    }

    @Test
    void theDialogOpensOnlyOnThisRunsStation() {
        assertSame(dialog, STATION.dialogFor(run, entity(true, RUN_ID, system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(false, RUN_ID, system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(true, "other", system), () -> dialog));
        assertNull(STATION.dialogFor(run, entity(true, RUN_ID, mock(StarSystemAPI.class)), () -> dialog));
        assertNull(STATION.dialogFor(run, null, () -> dialog));
    }
}
