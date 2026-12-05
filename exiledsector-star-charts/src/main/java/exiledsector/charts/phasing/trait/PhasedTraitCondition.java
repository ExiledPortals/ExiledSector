package exiledsector.charts.phasing.trait;

import com.fs.starfarer.api.impl.campaign.econ.BaseMarketConditionPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.charts.StarChartSettings;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.VanillaText;

import java.util.List;
import java.util.Map;

public class PhasedTraitCondition extends BaseMarketConditionPlugin {

    static final float TOOLTIP_PAD = 10f;
    static final String MINING_TAG = "mining";
    static final String FARMING_TAG = "farming";
    static final String AQUACULTURE_TAG = "aquaculture";

    static final Map<String, List<TraitEffect>> EFFECTS_BY_CONDITION = Map.of(
            "exiledSector_trait_neutron_mantle", List.of(
                    new TraitEffect.Supply(Commodities.ORE, 1, List.of(MINING_TAG)),
                    new TraitEffect.Supply(Commodities.RARE_ORE, 1, List.of(MINING_TAG)),
                    new TraitEffect.GroundDefences(1.25f)),
            "exiledSector_trait_wormhole_throat", List.of(new TraitEffect.Accessibility(0.1f)),
            "exiledSector_trait_hypershunt_bathed", List.of(new TraitEffect.MaxIndustries(1)),
            "exiledSector_trait_nanoforge_seams", List.of(new TraitEffect.ShipQuality(0.1f)),
            "exiledSector_trait_cryo_aquifers", List.of(new TraitEffect.Supply(Commodities.VOLATILES, 2, List.of(MINING_TAG))),
            "exiledSector_trait_furnace_heart", List.of(
                    new TraitEffect.Supply(Commodities.ORE, 2, List.of(MINING_TAG)),
                    new TraitEffect.Supply(Commodities.RARE_ORE, 1, List.of(MINING_TAG)),
                    new TraitEffect.Hazard(0.25f)),
            "exiledSector_trait_abyssal_bloom", List.of(
                    new TraitEffect.Supply(Commodities.FOOD, 1, List.of(FARMING_TAG, AQUACULTURE_TAG)),
                    new TraitEffect.Supply(Commodities.ORGANICS, 1, List.of(MINING_TAG))));

    protected List<TraitEffect> effects() {
        List<TraitEffect> effects = condition == null ? null : EFFECTS_BY_CONDITION.get(condition.getId());
        return effects == null ? List.of() : effects;
    }

    @Override
    public void apply(String id) {
        super.apply(id);
        boolean active = StarChartSettings.enabled();
        for (TraitEffect effect : effects()) {
            if (active) {
                effect.apply(market, id, condition.getName());
            } else {
                effect.unapply(market, id);
            }
        }
    }

    @Override
    public void unapply(String id) {
        super.unapply(id);
        for (TraitEffect effect : effects()) {
            effect.unapply(market, id);
        }
    }

    @Override
    protected void createTooltipAfterDescription(TooltipMakerAPI tooltip, boolean expanded) {
        super.createTooltipAfterDescription(tooltip, expanded);
        for (TraitEffect effect : effects()) {
            VanillaText.plainPara(tooltip, I18n.forGameText(effect::line), TOOLTIP_PAD,
                    effect.harmful() ? Misc.getNegativeHighlightColor() : Misc.getHighlightColor());
        }
        if (!StarChartSettings.enabled()) {
            VanillaText.plainPara(tooltip, Translation.gameText("chart.phasing.trait.inactive"), TOOLTIP_PAD, Misc.getGrayColor());
        }
    }
}
