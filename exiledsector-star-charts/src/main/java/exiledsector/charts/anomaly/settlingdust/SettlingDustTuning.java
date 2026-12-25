package exiledsector.charts.anomaly.settlingdust;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;

public record SettlingDustTuning(float effectPercent, int extraMaxStacks, float quantityPercentPerStack, float fleetSizePercentPerStack,
                                 boolean ionized) {

    public static final SettlingDustTuning NONE = of(ChartGenContext.none());
    private static final float PERCENT = 100f;

    public static SettlingDustTuning of(ChartGenContext context) {
        ChartGenContext lines = ChartGenContext.orNone(context);
        return new SettlingDustTuning(lines.anomalyPercent(ChartModifier.CHART_SETTLING_DUST_EFFECT_PERCENT),
                Math.round(lines.anomalyPercent(ChartModifier.CHART_SETTLING_DUST_MAX_STACKS)),
                lines.anomalyPercent(ChartModifier.CHART_SETTLING_DUST_QUANTITY_PERCENT), lines.anomalyPercent(ChartModifier.CHART_SETTLING_DUST_FLEET_SIZE_MULT),
                lines.anomalyOn(ChartModifier.CHART_SETTLING_DUST_IONIZED));
    }

    public static SettlingDustTuning ofRun(ChartRun run) {
        return run == null ? NONE : of(ChartRunEffects.contextOf(run));
    }

    public int maxStacks() {
        return Math.max(0, SettlingDust.BASE_MAX_STACKS + extraMaxStacks);
    }

    public float effectMult() {
        return Math.max(0f, 1f + effectPercent / PERCENT);
    }
}
