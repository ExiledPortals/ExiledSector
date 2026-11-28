package exiledsector.charts.tree;

import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.skills.SkillTier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasTreeEffectsTest {

    private static AtlasTreeType type(List<AppliedEffect> chartLines, List<AtlasEffects.Line> atlasLines) {
        return new AtlasTreeType("type", "Type", null, SkillTier.SMALL, chartLines, atlasLines, null, List.of());
    }

    @Test
    void chartLinesSumInFirstSeenOrderAndAtlasLinesInModifierOrder() {
        AtlasTreeType first = type(List.of(new AppliedEffect(ChartModifier.CHART_EXTRA_FLEETS, 1f)),
                List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_DENSE_NEBULA_CHANCE_PERCENT, 2f)));
        AtlasTreeType second = type(List.of(new AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 5f), new AppliedEffect(ChartModifier.CHART_EXTRA_FLEETS, 2f)),
                List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_VISIBILITY_LANES, 1f)));

        AtlasTreeEffects summed = AtlasTreeEffects.summedOver(List.of(first, second));

        assertEquals(List.of(new AppliedEffect(ChartModifier.CHART_EXTRA_FLEETS, 3f), new AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 5f)),
                summed.chartLines());
        assertEquals(List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_VISIBILITY_LANES, 1f),
                new AtlasEffects.Line(AtlasModifier.ATLAS_DENSE_NEBULA_CHANCE_PERCENT, 2f)), summed.atlasLines());
        assertFalse(summed.isEmpty());
    }

    @Test
    void typesWithoutEffectsSumToNothing() {
        AtlasTreeEffects summed = AtlasTreeEffects.summedOver(List.of(type(List.of(), List.of())));

        assertTrue(summed.isEmpty());
        assertEquals(AtlasTreeEffects.NONE, AtlasTreeEffects.summedOver(List.of()));
    }
}
