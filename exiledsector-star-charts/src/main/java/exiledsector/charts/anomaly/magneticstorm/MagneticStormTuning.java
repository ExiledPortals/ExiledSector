package exiledsector.charts.anomaly.magneticstorm;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;

public record MagneticStormTuning(boolean ionFrontAuroras, float ionFrontCraftingItemPercent, boolean flareAuroras, int extraLuckyModifiers) {

    public static final MagneticStormTuning NONE = new MagneticStormTuning(false, 0f, false, 0);

    public static MagneticStormTuning of(ChartGenContext context) {
        if (context == null) {
            return NONE;
        }
        return new MagneticStormTuning(
                context.anomalyOn(ChartModifier.CHART_MAGNETIC_STORM_ION_FRONT),
                context.anomalyPercent(ChartModifier.CHART_MAGNETIC_STORM_ION_FRONT_CRAFTING_ITEM_PERCENT),
                context.anomalyOn(ChartModifier.CHART_MAGNETIC_STORM_FLARE_AURORAS),
                context.anomalyCount(ChartModifier.CHART_MAGNETIC_STORM_LUCKY_MODIFIERS));
    }

    public boolean setsOffAuroras() {
        return ionFrontAuroras || flareAuroras;
    }
}
