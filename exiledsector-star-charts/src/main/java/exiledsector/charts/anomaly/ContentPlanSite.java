package exiledsector.charts.anomaly;

import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;

import java.util.function.Predicate;

public record ContentPlanSite(ChartTier tier, ChartGenContext context, Predicate<String> factionLoaded) {
}
