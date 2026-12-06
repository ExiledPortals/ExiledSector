package exiledsector.charts.phasing.trait;

import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketConditionAPI;
import com.fs.starfarer.api.campaign.econ.MutableCommodityQuantity;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.charts.StarChartSettings;
import exiledsector.testkit.TestLuna;
import org.json.CDL;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PhasedTraitConditionTest {

    private static final String MOD_ID = "furnace_mod";
    private static final String FURNACE_HEART_ID = "exiledSector_trait_furnace_heart";

    private final MutableStat hazard = new MutableStat(0f);
    private final Map<Industry, Map<String, MutableStat>> supplyByIndustry = new HashMap<>();
    private final List<Industry> industries = new ArrayList<>();
    private MarketAPI market;
    private Industry mining;
    private PhasedTraitCondition furnaceHeart;

    @BeforeEach
    void setUp() {
        market = mock(MarketAPI.class, Mockito.RETURNS_DEEP_STUBS);
        when(market.getHazard()).thenReturn(hazard);
        when(market.getIndustries()).thenReturn(industries);
        mining = industry("mining", "industry", "industrial");
        furnaceHeart = condition(new PhasedTraitCondition(), FURNACE_HEART_ID);
    }

    private Industry industry(String... tags) {
        Industry industry = mock(Industry.class);
        IndustrySpecAPI spec = mock(IndustrySpecAPI.class);
        when(spec.hasTag(anyString())).thenAnswer(invocation -> Set.of(tags).contains(invocation.<String>getArgument(0)));
        when(industry.getSpec()).thenReturn(spec);
        when(industry.isFunctional()).thenReturn(true);
        Map<String, MutableStat> supplies = new HashMap<>();
        supplyByIndustry.put(industry, supplies);
        when(industry.getSupply(anyString())).thenAnswer(invocation -> {
            MutableStat quantity = supplies.computeIfAbsent(invocation.getArgument(0), commodityId -> new MutableStat(0f));
            MutableCommodityQuantity supply = mock(MutableCommodityQuantity.class);
            when(supply.getQuantity()).thenReturn(quantity);
            return supply;
        });
        industries.add(industry);
        return industry;
    }

    private PhasedTraitCondition condition(PhasedTraitCondition plugin, String conditionId) {
        MarketConditionAPI condition = mock(MarketConditionAPI.class);
        when(condition.getId()).thenReturn(conditionId);
        when(condition.getName()).thenReturn("Furnace Heart");
        plugin.init(market, condition);
        return plugin;
    }

    private float supplied(String commodityId) {
        return supplied(mining, commodityId);
    }

    private float supplied(Industry industry, String commodityId) {
        MutableStat quantity = supplyByIndustry.get(industry).get(commodityId);
        return quantity == null ? 0f : quantity.getModifiedValue();
    }

    private static float hazardOf(String conditionId) {
        float points = 0f;
        for (TraitEffect effect : PhasedTraitCondition.EFFECTS_BY_CONDITION.get(conditionId)) {
            if (effect instanceof TraitEffect.Hazard hazardEffect) {
                points += hazardEffect.points();
            }
        }
        return points;
    }

    static Stream<Arguments> hazardOrSupplyConditions() {
        List<Arguments> rows = new ArrayList<>();
        new TreeMap<>(PhasedTraitCondition.EFFECTS_BY_CONDITION).forEach((conditionId, effects) -> {
            if (effects.stream().anyMatch(effect -> effect instanceof TraitEffect.Hazard || effect instanceof TraitEffect.Supply)) {
                rows.add(Arguments.of(conditionId, (Supplier<PhasedTraitCondition>) PhasedTraitCondition::new, conditionId));
            }
        });
        rows.add(Arguments.of("saved FurnaceHeart class", (Supplier<PhasedTraitCondition>) FurnaceHeart::new, FURNACE_HEART_ID));
        return rows.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hazardOrSupplyConditions")
    void aTraitAddsItsHazardAndSuppliesIndustriesCarryingAnyOfItsTags(String name, Supplier<PhasedTraitCondition> plugin, String conditionId) {
        industries.clear();
        Map<Industry, TraitEffect.Supply> suppliedIndustries = new LinkedHashMap<>();
        for (TraitEffect effect : PhasedTraitCondition.EFFECTS_BY_CONDITION.get(conditionId)) {
            if (effect instanceof TraitEffect.Supply supply) {
                for (String tag : supply.industryTags()) {
                    suppliedIndustries.put(industry(tag, "industry", "modded_extra_tag"), supply);
                }
            }
        }

        condition(plugin.get(), conditionId).apply(MOD_ID);

        assertEquals(hazardOf(conditionId), hazard.getModifiedValue(), 0.0001f);
        suppliedIndustries.forEach((industry, supply) -> assertEquals((float) supply.amount(), supplied(industry, supply.commodityId()), supply.toString()));
    }

    @Test
    void anIndustryWithoutTheTagGetsNoOutput() {
        Industry refining = industry("refining", "industry", "industrial");

        furnaceHeart.apply(MOD_ID);

        assertEquals(0f, supplied(refining, Commodities.ORE));
    }

    @Test
    void aTraitAppliesNothingWhileStarChartsAreSwitchedOff() {
        furnaceHeart.apply(MOD_ID);
        try (TestLuna luna = new TestLuna()) {
            luna.set(StarChartSettings.ENABLED_FIELD_ID, false);
            StarChartSettings.reloadSettings();
        }

        furnaceHeart.apply(MOD_ID);

        assertEquals(0f, hazard.getModifiedValue());
        assertEquals(0f, supplied(Commodities.ORE));
    }

    @Test
    void aDisruptedIndustryLosesTheOutputUntilItRecovers() {
        furnaceHeart.apply(MOD_ID);
        when(mining.isFunctional()).thenReturn(false);

        furnaceHeart.apply(MOD_ID);

        assertEquals(0f, supplied(Commodities.ORE));
        assertEquals(hazardOf(FURNACE_HEART_ID), hazard.getModifiedValue(), 0.0001f);
    }

    @Test
    void anUnknownConditionAppliesNothing() {
        condition(new PhasedTraitCondition(), "unknown_condition").apply(MOD_ID);

        assertEquals(0f, hazard.getModifiedValue());
        assertEquals(0f, supplied(Commodities.ORE));
    }

    @Test
    void everyShippedTraitConditionHasEffects() throws Exception {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve("data/config/exiledSector/phased_planet_traits.csv"), StandardCharsets.UTF_8);
        JSONArray rows = CDL.toJSONArray(csv.replace("\r\n", "\n"));
        for (int row = 0; row < rows.length(); row++) {
            String conditionId = rows.getJSONObject(row).optString("condition");
            assertTrue(PhasedTraitCondition.EFFECTS_BY_CONDITION.containsKey(conditionId), conditionId);
        }
    }

    @Test
    void unapplyingRemovesEveryEffect() {
        furnaceHeart.apply(MOD_ID);

        furnaceHeart.unapply(MOD_ID);

        assertEquals(0f, hazard.getModifiedValue());
        assertEquals(0f, supplied(Commodities.RARE_ORE));
    }
}
