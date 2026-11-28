package exiledsector.charts.tree;

import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record AtlasTreeEffects(List<AppliedEffect> chartLines, List<AtlasEffects.Line> atlasLines) {

    public static final AtlasTreeEffects NONE = new AtlasTreeEffects(List.of(), List.of());

    public AtlasTreeEffects {
        chartLines = List.copyOf(chartLines);
        atlasLines = List.copyOf(atlasLines);
    }

    public static AtlasTreeEffects summedOver(Collection<AtlasTreeType> types) {
        Map<ChartModifier, Float> chartTotals = new LinkedHashMap<>();
        Map<AtlasModifier, Float> atlasTotals = new EnumMap<>(AtlasModifier.class);
        for (AtlasTreeType type : types) {
            type.effects().forEach(line -> chartTotals.merge(line.effect(), line.value(), Float::sum));
            type.atlasEffects().forEach(line -> atlasTotals.merge(line.effect(), line.value(), Float::sum));
        }
        List<AppliedEffect> chartLines = new ArrayList<>();
        chartTotals.forEach((effect, value) -> chartLines.add(new AppliedEffect(effect, value)));
        List<AtlasEffects.Line> atlasLines = new ArrayList<>();
        atlasTotals.forEach((effect, value) -> atlasLines.add(new AtlasEffects.Line(effect, value)));
        return new AtlasTreeEffects(chartLines, atlasLines);
    }

    public boolean isEmpty() {
        return chartLines.isEmpty() && atlasLines.isEmpty();
    }
}
