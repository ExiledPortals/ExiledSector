package exiledsector.charts.effect;

import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.loot.ChartLootTotals;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.starchart.StarChart;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;

public final class ChartEffects implements ModifierEffects {

    public static final ChartEffects RESOLVER = new ChartEffects();

    private ChartEffects() {
    }

    public static void register() {
        ItemEffects.register(ItemType.STAR_CHART, RESOLVER);
        StarChart.useLootTotals(ChartLootTotals::lines);
    }

    @Override
    public ModifierEffect byName(String effectName) {
        ChartModifier effect = ChartModifier.byNameOrNull(effectName);
        return effect != null ? effect : ChartFactions.effectByName(effectName);
    }

    /*
     * @sps chart-effects.can-roll
     * @what Apply the roll restriction of a recognized chart modifier.
     * @params effectName - Effect name to look up, including supported aliases.
     * @sideEffects none
     * @returns The modifier's roll eligibility, or true for null and names outside the chart modifier enum.
     */
    @Override
    public boolean canRoll(String effectName) {
        ChartModifier effect = ChartModifier.byNameOrNull(effectName);
        return effect == null || effect.canRoll();
    }
}
