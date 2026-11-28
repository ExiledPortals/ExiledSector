package exiledsector.charts.anomaly;

import exiledsector.charts.run.ChartRun;

public interface RunWideRule {

    ChartAnomaly owner();

    String hookName();

    default String intelText(ChartRun run) {
        return null;
    }

    default void battleWon(AnomalyRun run) {
    }

    default float bossStarChartPercent(ChartRun run) {
        return 0f;
    }
}
