package exiledsector.charts.anomaly.listeningpost;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;

record DepotTuning(boolean garrisonLookouts, boolean instantAlarm, int unseenPrototypes, boolean raidOnly, int extraPrototypes, boolean huntingLookouts,
                   boolean lookoutPrototypes, boolean armedPost, boolean purgeHeld, int ledgerRewards, int maxStolenCharts) {

    static final DepotTuning NONE = new DepotTuning(false, false, 0, false, 0, false, false, false, false, 0, 0);

    static DepotTuning of(ChartRun run) {
        return run == null ? NONE : of(ChartRunEffects.contextOf(run));
    }

    static DepotTuning of(ChartGenContext context) {
        if (context == null) {
            return NONE;
        }
        return new DepotTuning(
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_GARRISON_PICKETS),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_INSTANT_ALARM),
                context.anomalyCount(ChartModifier.CHART_LISTENING_POST_UNSEEN_PROTOTYPES),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_RAID_ONLY),
                context.anomalyCount(ChartModifier.CHART_LISTENING_POST_PROTOTYPES),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_HUNTING_PICKETS),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_PICKET_PROTOTYPES),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_ARMED_STATION),
                context.anomalyOn(ChartModifier.CHART_LISTENING_POST_PURGE_HELD),
                context.anomalyCount(ChartModifier.CHART_LISTENING_POST_OFFICER_LEDGER),
                context.anomalyCount(ChartModifier.CHART_LISTENING_POST_STOLEN_CHARTS));
    }

    int prototypePicks(boolean reachedUnseen) {
        return reachedUnseen ? VaultPrototypes.PICKS + unseenPrototypes + extraPrototypes : 1 + extraPrototypes;
    }
}
