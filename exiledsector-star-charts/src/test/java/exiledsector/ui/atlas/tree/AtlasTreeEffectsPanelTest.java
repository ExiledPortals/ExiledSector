package exiledsector.ui.atlas.tree;

import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasModifier;
import exiledsector.charts.atlas.AtlasNames;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.tree.AtlasTreeEffectGroups;
import exiledsector.charts.tree.AtlasTreeEffects;
import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.RealCatalogue;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.Luck;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasTreeEffectsPanelTest {

    @BeforeEach
    void useEnglish() {
        Catalogue english = new Catalogue("en", RealCatalogue.entries("en"));
        I18n.install(english, english);
    }

    private static AtlasTreeEffectGroups.Group group(List<String> anomalyIds) {
        return new AtlasTreeEffectGroups.Group(anomalyIds, AtlasTreeEffects.NONE);
    }

    @Test
    void aGroupIsNamedForItsAnomaliesOrForEveryChartWhenItHasNone() {
        assertEquals(Translation.text("atlasTree.effects.everyChart"), AtlasTreeEffectsPanel.groupName(group(List.of())));
        assertEquals(AtlasNames.anomaly("spatial_breach"), AtlasTreeEffectsPanel.groupName(group(List.of("spatial_breach"))));
        assertEquals(AtlasNames.anomaly("anomalous_debris") + " and " + AtlasNames.anomaly("spatial_breach"),
                AtlasTreeEffectsPanel.groupName(group(List.of("anomalous_debris", "spatial_breach"))));
    }

    @Test
    void aGroupShowsItsChartLinesThenItsAtlasLinesAsTheTreeWordsThem() {
        AtlasTreeEffectGroups.Group group = new AtlasTreeEffectGroups.Group(List.of("spatial_breach"), new AtlasTreeEffects(
                List.of(new AppliedEffect(ChartModifier.CHART_SPATIAL_BREACH_CHANCE_PERCENT, 16f)),
                List.of(new AtlasEffects.Line(AtlasModifier.ATLAS_VISIBILITY_LANES, 2f))));

        assertEquals(List.of(AtlasTreeNodeText.chartLine(ChartModifier.CHART_SPATIAL_BREACH_CHANCE_PERCENT, 16f).plain(),
                        AtlasTreeNodeText.atlasLine(AtlasModifier.ATLAS_VISIBILITY_LANES, 2f).plain()),
                AtlasTreeEffectsPanel.lines(group, Luck.BASE_ROLLS).stream().map(StyledText::plain).toList());
    }
}
