package exiledsector.charts.phasing.trait;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.econ.CommoditySpecAPI;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.StatMods;

import java.util.List;

public sealed interface TraitEffect {

    void apply(MarketAPI market, String modId, String source);

    void unapply(MarketAPI market, String modId);

    String line();

    default boolean harmful() {
        return false;
    }

    private static int percent(float fraction) {
        return Math.round(fraction * 100f);
    }

    record Hazard(float points) implements TraitEffect {
        public void apply(MarketAPI market, String modId, String source) {
            market.getHazard().modifyFlat(modId, points, source);
        }

        public void unapply(MarketAPI market, String modId) {
            market.getHazard().unmodifyFlat(modId);
        }

        public String line() {
            return Translation.msg("chart.phasing.trait.hazard").arg("value", percent(points)).text();
        }

        @Override
        public boolean harmful() {
            return points > 0f;
        }
    }

    record Accessibility(float points) implements TraitEffect {
        public void apply(MarketAPI market, String modId, String source) {
            market.getAccessibilityMod().modifyFlat(modId, points, source);
        }

        public void unapply(MarketAPI market, String modId) {
            market.getAccessibilityMod().unmodifyFlat(modId);
        }

        public String line() {
            return Translation.msg("chart.phasing.trait.accessibility").arg("value", percent(points)).text();
        }
    }

    record MaxIndustries(int count) implements TraitEffect {
        public void apply(MarketAPI market, String modId, String source) {
            market.getStats().getDynamic().getMod(Stats.MAX_INDUSTRIES).modifyFlat(modId, count, source);
        }

        public void unapply(MarketAPI market, String modId) {
            market.getStats().getDynamic().getMod(Stats.MAX_INDUSTRIES).unmodifyFlat(modId);
        }

        public String line() {
            return Translation.msg("chart.phasing.trait.maxIndustries").arg("value", count).text();
        }
    }

    record ShipQuality(float points) implements TraitEffect {
        public void apply(MarketAPI market, String modId, String source) {
            market.getStats().getDynamic().getMod(Stats.PRODUCTION_QUALITY_MOD).modifyFlat(modId, points, source);
        }

        public void unapply(MarketAPI market, String modId) {
            market.getStats().getDynamic().getMod(Stats.PRODUCTION_QUALITY_MOD).unmodifyFlat(modId);
        }

        public String line() {
            return Translation.msg("chart.phasing.trait.shipQuality").arg("value", percent(points)).text();
        }
    }

    record GroundDefences(float multiplier) implements TraitEffect {
        public void apply(MarketAPI market, String modId, String source) {
            market.getStats().getDynamic().getMod(Stats.GROUND_DEFENSES_MOD).modifyMult(modId, multiplier, source);
        }

        public void unapply(MarketAPI market, String modId) {
            market.getStats().getDynamic().getMod(Stats.GROUND_DEFENSES_MOD).unmodifyMult(modId);
        }

        public String line() {
            return Translation.msg("chart.phasing.trait.groundDefences").arg("value", percent(multiplier - 1f)).text();
        }
    }

    record Supply(String commodityId, int amount, List<String> industryTags) implements TraitEffect {
        public Supply {
            industryTags = List.copyOf(industryTags);
        }

        public void apply(MarketAPI market, String modId, String source) {
            for (Industry industry : taggedIndustries(market)) {
                StatMods.setFlat(industry.getSupply(commodityId).getQuantity(), modId, industry.isFunctional() ? amount : 0f, source);
            }
        }

        public void unapply(MarketAPI market, String modId) {
            for (Industry industry : taggedIndustries(market)) {
                industry.getSupply(commodityId).getQuantity().unmodifyFlat(modId);
            }
        }

        List<Industry> taggedIndustries(MarketAPI market) {
            List<Industry> industries = market.getIndustries();
            if (industries == null) {
                return List.of();
            }
            return industries.stream().filter(this::hasIndustryTag).toList();
        }

        private boolean hasIndustryTag(Industry industry) {
            IndustrySpecAPI spec = industry == null ? null : industry.getSpec();
            return spec != null && industryTags.stream().anyMatch(spec::hasTag);
        }

        public String line() {
            CommoditySpecAPI commodity = Global.getSettings().getCommoditySpec(commodityId);
            String commodityName = commodity == null ? commodityId : commodity.getLowerCaseName();
            return Translation.msg("chart.phasing.trait.supply").arg("value", amount).arg("commodity", commodityName).text();
        }
    }
}
