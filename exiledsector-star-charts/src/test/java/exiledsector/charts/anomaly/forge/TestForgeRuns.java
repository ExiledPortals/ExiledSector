package exiledsector.charts.anomaly.forge;

import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;

import java.util.List;

public final class TestForgeRuns {

    private TestForgeRuns() {
    }

    public static ChartRun liveDerelictForge(String runId, List<ForgePrograms.Program> programs, int runs) {
        ChartRun run = new ChartRun(runId, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(1, "pirates", "boss", 3, 2, List.of(DerelictForge.ANOMALY_ID)));
        run.recordArrival();
        ForgeStates.record(ForgeStates.of(run, ForgeSite.DERELICT_FORGE), programs, runs, null);
        ChartRuns.store(run);
        return run;
    }
}
