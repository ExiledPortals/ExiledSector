package exiledsector.charts.anomaly.excavation;

import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;

public record ExcavationTuning(boolean openShafts, boolean collapsedShafts, boolean twinShafts, int guardianInhibitors, int raidInhibitors,
                               boolean secondCavern, float secondCavernFleetSizePercent, int secondCavernInhibitors, boolean frigatesOnly,
                               boolean cruisersAllowed, float sightRadiusPercent, float openShaftInhibitorPercent, boolean corruptibleGuardians,
                               int corruptedGuardianInhibitors, float inhibitorPercentPerDust) {

    public static final ExcavationTuning NONE = of(ChartGenContext.none());

    public static ExcavationTuning of(ChartGenContext context) {
        ChartGenContext lines = ChartGenContext.orNone(context);
        return new ExcavationTuning(lines.anomalyOn(ChartModifier.CHART_EXCAVATION_OPEN_SHAFTS), lines.anomalyOn(ChartModifier.CHART_EXCAVATION_COLLAPSED_SHAFTS),
                lines.anomalyOn(ChartModifier.CHART_EXCAVATION_TWIN_SHAFTS), lines.anomalyCount(ChartModifier.CHART_EXCAVATION_GUARDIAN_INHIBITORS),
                lines.anomalyCount(ChartModifier.CHART_EXCAVATION_RAID_INHIBITORS), lines.anomalyOn(ChartModifier.CHART_EXCAVATION_SECOND_CAVERN),
                lines.anomalyPercent(ChartModifier.CHART_EXCAVATION_SECOND_CAVERN_FLEET_SIZE_MULT),
                lines.anomalyCount(ChartModifier.CHART_EXCAVATION_SECOND_CAVERN_INHIBITORS), lines.anomalyOn(ChartModifier.CHART_EXCAVATION_FRIGATES_ONLY),
                lines.anomalyOn(ChartModifier.CHART_EXCAVATION_CRUISERS_ALLOWED), lines.anomalyPercent(ChartModifier.CHART_EXCAVATION_SIGHT_RADIUS_PERCENT),
                lines.anomalyPercent(ChartModifier.CHART_EXCAVATION_OPEN_SHAFT_INHIBITOR_PERCENT),
                lines.anomalyOn(ChartModifier.CHART_EXCAVATION_CORRUPTIBLE_GUARDIANS),
                lines.anomalyCount(ChartModifier.CHART_EXCAVATION_CORRUPTED_GUARDIAN_INHIBITORS),
                lines.anomalyPercent(ChartModifier.CHART_EXCAVATION_INHIBITOR_PERCENT_PER_DUST));
    }

    public static ExcavationTuning ofRun(ChartRun run) {
        return run == null ? NONE : of(ChartRunEffects.contextOf(run));
    }

    public static ExcavationTuning ofHost(AnomalyRun host) {
        return host == null ? NONE : of(host.context());
    }
}
