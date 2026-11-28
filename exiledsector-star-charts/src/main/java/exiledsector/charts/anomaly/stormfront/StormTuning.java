package exiledsector.charts.anomaly.stormfront;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;

record StormTuning(float heldSpeedReducedPercent, int redactedFrigatesMost, boolean captured, float capturedImmutableChancePercent,
                   boolean luckyBiomeModifiers, int officerExtraRewards) {

    static final StormTuning NONE = new StormTuning(0f, 0, false, 0f, false, 0);

    static StormTuning of(ChartRun run) {
        return run == null ? NONE : of(ChartRunEffects.contextOf(run));
    }

    static StormTuning of(ChartGenContext context) {
        if (context == null) {
            return NONE;
        }
        return new StormTuning(
                context.anomalyPercent(ChartModifier.CHART_STORM_FRONT_HELD_SPEED_PERCENT),
                context.anomalyCount(ChartModifier.CHART_STORM_FRONT_REDACTED_FRIGATES),
                context.anomalyOn(ChartModifier.CHART_STORM_FRONT_CAPTURED),
                context.anomalyPercent(ChartModifier.CHART_STORM_FRONT_CAPTURED_IMMUTABLE_CHANCE_PERCENT),
                context.anomalyOn(ChartModifier.CHART_STORM_FRONT_LUCKY_BIOME_MODIFIERS),
                context.anomalyCount(ChartModifier.CHART_STORM_FRONT_OFFICER_EXTRA_REWARDS));
    }

    int redactedFrigatesFewest() {
        return StormRules.redactedFrigatesFewest(redactedFrigatesMost);
    }
}
