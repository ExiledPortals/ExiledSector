package exiledsector.charts.generation;

import exiledsector.charts.effect.ChartModifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppliedEffectCodecTest {

    @Test
    void effectsSurviveARoundTrip() {
        List<ChartGenContext.AppliedEffect> effects = List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 25f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_BASE_FLEETS, 2f));

        assertEquals(effects, AppliedEffectCodec.decode(AppliedEffectCodec.encode(effects)));
    }

    @Test
    void aMalformedValueDropsOnlyItsOwnEffect() {
        List<ChartGenContext.AppliedEffect> decoded = AppliedEffectCodec.decode("CHART_FLEET_SIZE_PERCENT:lots;CHART_BASE_FLEETS:2.0");

        assertEquals(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_BASE_FLEETS, 2f)), decoded);
    }

    @Test
    void unknownEffectsAndMissingTextDecodeToNothing() {
        assertEquals(List.of(), AppliedEffectCodec.decode("NOT_AN_EFFECT:1.0"));
        assertEquals(List.of(), AppliedEffectCodec.decode(null));
    }
}
