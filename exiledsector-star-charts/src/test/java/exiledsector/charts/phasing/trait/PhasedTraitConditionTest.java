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
import org.json.CDL;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PhasedTraitConditionTest {

    private static final String MOD_ID = "furnace_mod";
    private static final String FURNACE_HEART_ID = "exiledSector_trait_furnace_heart";
    private static final String ABYSSAL_BLOOM_ID = "exiledSector_trait_abyssal_bloom";

    private final MutableStat hazard = new MutableStat(0f);
    private final Map<Industry, Map<String, MutableStat>> supplyByIndustry = new HashMap<>();
    private final List<Industry> industries = new ArrayList<>();
    private MarketAPI market;
    private Industry mining;
    private PhasedTraitCondition furnaceHeart;

    @BeforeEach
    void setUp() {
        market = mock(MarketAPI.class);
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

    @AfterEach
    void tearDown() {
        StarChartSettings.setEnabledForTests(StarChartSettings.DEFAULT_ENABLED);
    }

    private float supplied(String commodityId) {
        return supplied(mining, commodityId);
    }

    private float supplied(Industry industry, String commodityId) {
        MutableStat quantity = supplyByIndustry.get(industry).get(commodityId);
        return quantity == null ? 0f : quantity.getModifiedValue();
    }

    @Test
    void aTraitAddsItsHazardAndMiningOutput() {
        furnaceHeart.apply(MOD_ID);

        assertEquals(0.25f, hazard.getModifiedValue(), 0.0001f);
        assertEquals(2f, supplied(Commodities.ORE));
        assertEquals(1f, supplied(Commodities.RARE_ORE));
    }

    @Test
    void aModdedIndustryWithTheMiningTagGetsTheMiningOutput() {
        industries.clear();
        Industry megaplex = industry("mining", "industry", "industrial", "lost_tech", "aotd_mining");

        furnaceHeart.apply(MOD_ID);

        assertEquals(2f, supplied(megaplex, Commodities.ORE));
        assertEquals(1f, supplied(megaplex, Commodities.RARE_ORE));
    }

    @Test
    void anIndustryWithoutTheTagGetsNoOutput() {
        Industry refining = industry("refining", "industry", "industrial");

        furnaceHeart.apply(MOD_ID);

        assertEquals(0f, supplied(refining, Commodities.ORE));
    }

    @Test
    void foodGoesToFarmingAndAquacultureTaggedIndustries() {
        industries.clear();
        Industry farming = industry("farming", "industry", "rural");
        Industry fishingHarbour = industry("aquaculture", "industry", "starter");

        condition(new PhasedTraitCondition(), ABYSSAL_BLOOM_ID).apply(MOD_ID);

        assertEquals(1f, supplied(farming, Commodities.FOOD));
        assertEquals(1f, supplied(fishingHarbour, Commodities.FOOD));
    }

    @Test
    void aTraitAppliesNothingWhileStarChartsAreSwitchedOff() {
        furnaceHeart.apply(MOD_ID);
        StarChartSettings.setEnabledForTests(false);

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
        assertEquals(0.25f, hazard.getModifiedValue(), 0.0001f);
    }

    @Test
    void aSavedTraitClassStillAppliesTheEffectsOfItsCondition() {
        condition(new FurnaceHeart(), FURNACE_HEART_ID).apply(MOD_ID);

        assertEquals(0.25f, hazard.getModifiedValue(), 0.0001f);
        assertEquals(2f, supplied(Commodities.ORE));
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
