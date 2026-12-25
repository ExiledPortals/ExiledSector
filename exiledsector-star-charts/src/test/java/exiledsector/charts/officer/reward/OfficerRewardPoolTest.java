package exiledsector.charts.officer.reward;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemUnlock;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.loot.LootMultipliers;
import exiledsector.items.modifier.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OfficerRewardPoolTest {

    private static final String RIFT = "abyssal_rift";
    private static final String BELT = "storm_belt";
    private static final String CHRONAL = "TIMEFLOW_PERCENT_ABYSSAL_RIFT";
    private static final String CHARGED = "ARMOR_PERCENT_STORM_BELT";
    private static final String BRIDGE = "test_bridge";
    private static final String EMITTER = "test_emitter";
    private static final int DRAWS = 20000;
    private static final double TOLERANCE = 0.02;
    private static final PoolEntry HULL_PREFIX = PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 4f, 6f, 1f);
    private static final PoolEntry HULL_UNIQUE = PoolEntry.of(ModifierSlot.UNIQUE, "HULL_PERCENT", 4f, 6f, 1f);

    private static RewardCandidate candidate(RewardKind kind, String id, float weight) {
        return new RewardCandidate(CarriedItem.of(kind, id), weight);
    }

    @Test
    void offersNeverRepeatAnItem() {
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.HULL_ITEM, List.of(candidate(RewardKind.HULL_ITEM, "a", 5f), candidate(RewardKind.HULL_ITEM, "b", 1f)),
                RewardKind.CRAFTING_ITEM, List.of(candidate(RewardKind.CRAFTING_ITEM, "c", 9f), candidate(RewardKind.CRAFTING_ITEM, "d", 1f)),
                RewardKind.UNIQUE, List.of(candidate(RewardKind.UNIQUE, "e", 1f)));
        Map<RewardKind, Float> shares = Map.of(RewardKind.HULL_ITEM, 50f, RewardKind.CRAFTING_ITEM, 45f, RewardKind.UNIQUE, 5f);
        Random random = new Random(3L);
        for (int draw = 0; draw < 500; draw++) {
            List<CarriedItem> offers = OfficerRewardPool.offers(candidates, shares, OfficerRewardPool.OFFER_COUNT, random);

            assertEquals(OfficerRewardPool.OFFER_COUNT, offers.size());
            assertEquals(OfficerRewardPool.OFFER_COUNT, new HashSet<>(offers).size());
        }
    }

    @Test
    void theFirstOfferFollowsTheKindSharesThenTheWeightsWithinAKind() {
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.HULL_ITEM, List.of(candidate(RewardKind.HULL_ITEM, "a", 3f), candidate(RewardKind.HULL_ITEM, "b", 1f)),
                RewardKind.CRAFTING_ITEM, List.of(candidate(RewardKind.CRAFTING_ITEM, "c", 100f)));
        Map<RewardKind, Float> shares = Map.of(RewardKind.HULL_ITEM, 75f, RewardKind.CRAFTING_ITEM, 25f);
        Map<String, Integer> picks = new HashMap<>();
        Random random = new Random(7L);
        for (int draw = 0; draw < DRAWS; draw++) {
            picks.merge(OfficerRewardPool.offers(candidates, shares, 1, random).get(0).id(), 1, Integer::sum);
        }

        assertEquals(0.5625, picks.get("a") / (double) DRAWS, TOLERANCE);
        assertEquals(0.1875, picks.get("b") / (double) DRAWS, TOLERANCE);
        assertEquals(0.25, picks.get("c") / (double) DRAWS, TOLERANCE);
    }

    @Test
    void kindsWithoutAShareAndCandidatesWithoutWeightAreNeverOffered() {
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.HULL_ITEM, List.of(candidate(RewardKind.HULL_ITEM, "a", 1f), candidate(RewardKind.HULL_ITEM, "weightless", 0f)),
                RewardKind.ENGRAM, List.of(candidate(RewardKind.ENGRAM, "unshared", 1f)),
                RewardKind.UNIQUE, List.of());
        Map<RewardKind, Float> shares = Map.of(RewardKind.HULL_ITEM, 10f, RewardKind.UNIQUE, 90f);

        for (long seed = 0L; seed < 50L; seed++) {
            assertEquals(List.of(CarriedItem.of(RewardKind.HULL_ITEM, "a")),
                    OfficerRewardPool.offers(candidates, shares, OfficerRewardPool.OFFER_COUNT, new Random(seed)));
        }
    }

    private static void loadRewards(JSONArray rows) {
        TestCsv.load(OfficerRewardTable.ID_COLUMN, OfficerRewardTable.PATH, rows, OfficerRewardTable::load);
    }

    private static void registerCraftingTiers() throws Exception {
        loadRewards(new JSONArray()
                .put(new JSONObject().put("id", "low_a").put("category", "crafting_item").put("tier", "low"))
                .put(new JSONObject().put("id", "low_b").put("category", "crafting_item").put("tier", "low"))
                .put(new JSONObject().put("id", "mid_a").put("category", "crafting_item").put("tier", "mid"))
                .put(new JSONObject().put("id", "high_a").put("category", "crafting_item").put("tier", "high")));
    }

    @Test
    void aCategorysShareSplitsOverItsGroupsByTheirItemWeights() throws Exception {
        registerCraftingTiers();
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.CRAFTING_ITEM, List.of(candidate(RewardKind.CRAFTING_ITEM, "low_a", 4f), candidate(RewardKind.CRAFTING_ITEM, "low_b", 2f),
                        candidate(RewardKind.CRAFTING_ITEM, "mid_a", 3f), candidate(RewardKind.CRAFTING_ITEM, "high_a", 1f)),
                RewardKind.ENGRAM, List.of(candidate(RewardKind.ENGRAM, "engram_a", 50f)));

        Map<RewardGroup, Float> shares = OfficerRewardPool.groupShares(OfficerRewardPool.grouped(candidates),
                Map.of(RewardKind.CRAFTING_ITEM, 30f, RewardKind.ENGRAM, 8f));

        assertEquals(Map.of(RewardGroup.LOW_CRAFTING, 18f, RewardGroup.MID_CRAFTING, 9f, RewardGroup.HIGH_CRAFTING, 3f, RewardGroup.ENGRAM, 8f),
                shares);
    }

    @Test
    void theThreeOffersAreThreeDifferentGroups() throws Exception {
        registerCraftingTiers();
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.CRAFTING_ITEM, List.of(candidate(RewardKind.CRAFTING_ITEM, "low_a", 90f), candidate(RewardKind.CRAFTING_ITEM, "low_b", 90f),
                        candidate(RewardKind.CRAFTING_ITEM, "mid_a", 5f), candidate(RewardKind.CRAFTING_ITEM, "high_a", 5f)),
                RewardKind.HULL_ITEM, List.of(candidate(RewardKind.HULL_ITEM, "a", 1f), candidate(RewardKind.HULL_ITEM, "b", 1f)));
        Map<RewardKind, Float> shares = Map.of(RewardKind.CRAFTING_ITEM, 90f, RewardKind.HULL_ITEM, 10f);
        Random random = new Random(11L);
        for (int draw = 0; draw < 500; draw++) {
            List<CarriedItem> offers = OfficerRewardPool.offers(candidates, shares, OfficerRewardPool.OFFER_COUNT, random);

            assertEquals(OfficerRewardPool.OFFER_COUNT, offers.stream().map(RewardGroup::of).distinct().count(), offers.toString());
        }
    }

    @Test
    void theShippedTablesOfferRarerCraftingTiersLessOften() throws Exception {
        loadRewards(ChartTables.csvRows(OfficerRewardTable.PATH));
        StarChartCipher.registerAll();
        TestCsv.load("item", CraftingDrops.DATA_PATH, ChartTables.csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
        for (int tier : new int[]{1, 8, 15}) {
            RewardContext context = new RewardContext(tier, null, null, biomeId -> false, definition -> true, itemId -> true,
                    LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(tier)));

            Map<RewardGroup, Float> shares = OfficerRewardPool.groupShares(OfficerRewardPool.grouped(OfficerRewardPool.candidates(context,
                    new Random(1L))), OfficerRewardTable.shares());

            float low = shares.get(RewardGroup.LOW_CRAFTING);
            float mid = shares.get(RewardGroup.MID_CRAFTING);
            float high = shares.get(RewardGroup.HIGH_CRAFTING);
            assertTrue(low > mid && mid > high && high > 0f, tier + ": " + shares);
            assertEquals(OfficerRewardTable.shares().get(RewardKind.CRAFTING_ITEM), low + mid + high, 0.001f);
            assertEquals(OfficerRewardTable.shares().get(RewardKind.FEEDSTOCK), shares.get(RewardGroup.FEEDSTOCK), 0.001f);
            assertEquals(OfficerRewardTable.shares().get(RewardKind.INHIBITOR), shares.get(RewardGroup.INHIBITOR), 0.001f);
        }
    }

    @Test
    void aHigherCraftingRarityOffersRarerCraftingItemsMoreOften() throws Exception {
        loadRewards(ChartTables.csvRows(OfficerRewardTable.PATH));
        StarChartCipher.registerAll();
        TestCsv.load("item", CraftingDrops.DATA_PATH, ChartTables.csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
        RewardContext base = new RewardContext(1, null, null, biomeId -> false, definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(1f));
        RewardContext rarer = new RewardContext(1, null, null, biomeId -> false, definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(3f));

        Map<RewardGroup, Float> baseShares = OfficerRewardPool.groupShares(OfficerRewardPool.grouped(OfficerRewardPool.candidates(base,
                new Random(1L))), OfficerRewardTable.shares());
        Map<RewardGroup, Float> rarerShares = OfficerRewardPool.groupShares(OfficerRewardPool.grouped(OfficerRewardPool.candidates(rarer,
                new Random(1L))), OfficerRewardTable.shares());

        assertTrue(rarerShares.get(RewardGroup.LOW_CRAFTING) < baseShares.get(RewardGroup.LOW_CRAFTING), rarerShares.toString());
        assertTrue(rarerShares.get(RewardGroup.HIGH_CRAFTING) > baseShares.get(RewardGroup.HIGH_CRAFTING), rarerShares.toString());
    }

    @Test
    void pickingAFeedstockRollsItsCountFromItsRow() throws Exception {
        loadRewards(new JSONArray().put(new JSONObject().put("id", "test_feedstock").put("category", "feedstock").put("weight", "1")
                .put("min_count", "4").put("max_count", "9")));
        Random random = new Random(23L);
        TreeSet<Integer> counts = new TreeSet<>();
        for (int pick = 0; pick < 2000; pick++) {
            counts.add(OfficerRewardPool.picked(CarriedItem.of(RewardKind.FEEDSTOCK, "test_feedstock"), random).baseCount());
        }

        assertEquals(4, counts.first());
        assertEquals(9, counts.last());
        assertEquals(1, OfficerRewardPool.picked(CarriedItem.of(RewardKind.STAR_CHART, "some_chart").withCount(3), random).baseCount());
    }

    @Test
    void theShownPoolLeavesOutUniquesTheSectorHasNotUnlocked() {
        ItemDefinitions.register(List.of(definition(BRIDGE, HullItemType.BRIDGE), unique("test_planetkiller_core", "found_planetkiller"),
                unique("test_open_unique", "")));
        MemoryAPI memory = mock(MemoryAPI.class);
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(30);
        SectorAPI sector = mock(SectorAPI.class);
        when(sector.getMemoryWithoutUpdate()).thenReturn(memory);
        when(sector.getPlayerStats()).thenReturn(playerStats);
        Predicate<ItemDefinition> canDrop = definition -> ItemUnlock.canDrop(definition, sector);

        assertEquals(List.of("test_open_unique"), ids(OfficerRewardPool.possible(RewardGroup.UNIQUE, canDrop, itemId -> true)));
        assertEquals(List.of(BRIDGE), ids(OfficerRewardPool.possible(RewardGroup.HULL_ITEM, canDrop, itemId -> true)));
        assertFalse(RewardContext.itemAllowedIn(sector).test(ItemDefinitions.get("test_planetkiller_core")));

        when(memory.getBoolean("$pk_recovered")).thenReturn(true);
        assertEquals(List.of("test_planetkiller_core", "test_open_unique"),
                ids(OfficerRewardPool.possible(RewardGroup.UNIQUE, canDrop, itemId -> true)));
    }

    @Test
    void theShownCraftingPoolLeavesOutCraftingItemsThatCannotBeUsed() throws Exception {
        registerCraftingTiers();

        assertEquals(List.of("low_b"), ids(OfficerRewardPool.possible(RewardGroup.LOW_CRAFTING, definition -> true, "low_b"::equals)));
    }

    @Test
    void aCorruptedTierRunOffersAndDropsStarChartsOfTheHighestNormalTier() throws Exception {
        StarChartFixtures.registerShipped();
        int corrupted = ChartTiers.HIGHEST_TIER;
        List<CarriedItem> atCorrupted = OfficerRewardPool.candidates(new RewardContext(corrupted, null, null, biomeId -> false,
                definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(corrupted))), new Random(1L))
                .get(RewardKind.STAR_CHART).stream().map(RewardCandidate::item).toList();
        List<CarriedItem> atHighest = OfficerRewardPool.candidates(new RewardContext(ChartTiers.HIGHEST_DROP_TIER, null, null, biomeId -> false,
                definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(ChartTiers.HIGHEST_DROP_TIER))), new Random(1L))
                .get(RewardKind.STAR_CHART).stream().map(RewardCandidate::item).toList();

        assertFalse(atHighest.isEmpty());
        assertEquals(atHighest, atCorrupted);
    }

    @Test
    void doctrineArchivesAreOfferedByTheirTableWeightWhateverTheOfficersFaction() throws Exception {
        ItemDefinitions.register(List.of(definition("test_hegemony_archive", HullItemType.SUBROUTINE), definition("test_luddic_archive", HullItemType.SUBROUTINE),
                definition("test_locked_archive", HullItemType.SUBROUTINE)));
        loadRewards(new JSONArray()
                .put(new JSONObject().put("id", "test_hegemony_archive").put("category", "doctrine_archive").put("weight", "1"))
                .put(new JSONObject().put("id", "test_luddic_archive").put("category", "doctrine_archive").put("weight", "3"))
                .put(new JSONObject().put("id", "test_locked_archive").put("category", "doctrine_archive").put("weight", "1"))
                .put(new JSONObject().put("id", "test_missing_archive").put("category", "doctrine_archive").put("weight", "1")));
        Predicate<ItemDefinition> allowed = definition -> !"test_locked_archive".equals(definition.id());
        RewardContext context = new RewardContext(5, "hegemony", null, biomeId -> false, allowed, itemId -> true,
                LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(5)));

        List<RewardCandidate> archives = OfficerRewardPool.candidates(context, new Random(1L)).get(RewardKind.DOCTRINE_ARCHIVE);

        assertEquals(List.of(candidate(RewardKind.DOCTRINE_ARCHIVE, "test_hegemony_archive", 1f), candidate(RewardKind.DOCTRINE_ARCHIVE, "test_luddic_archive", 3f)),
                archives);
        assertEquals(List.of("test_hegemony_archive", "test_luddic_archive"), ids(OfficerRewardPool.possible(RewardGroup.DOCTRINE_ARCHIVE, allowed, itemId -> true)));
        assertEquals(1, OfficerRewardPool.picked(CarriedItem.of(RewardKind.DOCTRINE_ARCHIVE, "test_luddic_archive"), new Random(2L)).baseCount());
    }

    @Test
    void theHullItemGroupRollsFromEveryHullItemTypeWhileBiomeItemsStaySectionItems() {
        ItemDefinitions.register(List.of(definition(BRIDGE, HullItemType.BRIDGE), definition("test_conduit", HullItemType.SUBROUTINE),
                definition("test_archive", HullItemType.DOCTRINE_ARCHIVE), unique("test_open_unique", "")));
        RewardContext context = new RewardContext(5, "hegemony", null, biomeId -> false, definition -> true, itemId -> true,
                LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(5)));

        List<RewardCandidate> hullItemCandidates = OfficerRewardPool.candidates(context, new Random(1L)).get(RewardKind.HULL_ITEM);

        assertEquals(List.of(BRIDGE, "test_conduit", "test_archive"), hullItemCandidates.stream().map(candidate -> candidate.item().id()).toList());
        float sectionWeight = hullItemCandidates.get(0).weight();
        assertEquals(sectionWeight, hullItemCandidates.get(1).weight());
        assertEquals(sectionWeight * OfficerRewardPool.DOCTRINE_ARCHIVE_HULL_ITEM_WEIGHT_MULT, hullItemCandidates.get(2).weight());
        assertEquals(List.of(BRIDGE, "test_conduit", "test_archive"), ids(OfficerRewardPool.possible(RewardGroup.HULL_ITEM, definition -> true, itemId -> true)));
        assertEquals(List.of(BRIDGE), ids(OfficerRewardPool.possible(RewardGroup.BIOME_HULL_ITEM, definition -> true, itemId -> true)));
        assertEquals(List.of("test_open_unique"), ids(OfficerRewardPool.possible(RewardGroup.UNIQUE, definition -> true, itemId -> true)));
    }

    private static ItemDefinition unique(String id, String unlock) {
        return TestItemDefinition.definition(id, HullItemType.BRIDGE).unique().uniqueModifiers(HULL_UNIQUE).unlock(unlock).build();
    }

    private static List<String> ids(List<CarriedItem> items) {
        return items.stream().map(CarriedItem::id).toList();
    }

    @Test
    void anEmptyPoolOffersNothing() {
        assertTrue(OfficerRewardPool.offers(Map.of(), Map.of(RewardKind.HULL_ITEM, 35f), OfficerRewardPool.OFFER_COUNT, new Random(1L)).isEmpty());
    }

    @Test
    void pickingAnItemRollsItsHiddenCountByTier() throws Exception {
        loadRewards(ChartTables.csvRows(OfficerRewardTable.PATH));
        Set<Integer> lowCounts = new TreeSet<>();
        Set<Integer> inhibitorCounts = new TreeSet<>();
        Set<Integer> highCounts = new TreeSet<>();
        Random random = new Random(19L);
        for (int pick = 0; pick < 1000; pick++) {
            lowCounts.add(OfficerRewardPool.picked(CarriedItem.of(RewardKind.CRAFTING_ITEM, "exiledSector_augmentation_nanoswarm"), random).baseCount());
            inhibitorCounts.add(OfficerRewardPool.picked(CarriedItem.of(RewardKind.INHIBITOR, "exiledSector_prefix_inhibitor"), random).baseCount());
            highCounts.add(OfficerRewardPool.picked(CarriedItem.of(RewardKind.CRAFTING_ITEM, "exiledSector_replicator_nanoseed"), random).baseCount());
        }

        assertEquals(countsUpTo(OfficerRewardTable.tierOf("exiledSector_augmentation_nanoswarm")), lowCounts);
        assertEquals(countsUpTo(OfficerRewardTable.tierOf("exiledSector_prefix_inhibitor")), inhibitorCounts);
        assertEquals(countsUpTo(OfficerRewardTable.tierOf("exiledSector_replicator_nanoseed")), highCounts);
    }

    private static Set<Integer> countsUpTo(CraftingTier tier) {
        return IntStream.rangeClosed(1, tier.maxCount()).boxed().collect(Collectors.toSet());
    }

    @Test
    void pickedItemsOutsideTheCountedCategoriesAreSingleCopies() throws Exception {
        loadRewards(ChartTables.csvRows(OfficerRewardTable.PATH));
        Random random = new Random(2L);
        CarriedItem biomeItem = new CarriedItem(RewardKind.BIOME_HULL_ITEM, BRIDGE, RIFT, 4);

        assertEquals(biomeItem.withCount(1), OfficerRewardPool.picked(biomeItem, random));
        assertEquals(1, OfficerRewardPool.picked(CarriedItem.of(RewardKind.ENGRAM, "some_engram").withCount(5), random).baseCount());
        assertEquals(1, OfficerRewardPool.picked(CarriedItem.of(RewardKind.CRAFTING_ITEM, "not_in_the_table"), random).baseCount());
    }

    private void registerBiomeFixture() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(modifierRow(CHRONAL, "TIMEFLOW_PERCENT:3:5", "Chronal"))
                .put(modifierRow(CHARGED, "ARMOR_PERCENT:3:5", "Charged")));
        ItemDefinitions.register(List.of(definition(BRIDGE, HullItemType.BRIDGE), definition(EMITTER, HullItemType.SHIELD_GENERATOR)));
        BiomeModifiers.register(new JSONArray()
                .put(biomeRow(CHRONAL, RIFT, "bridge"))
                .put(biomeRow(CHARGED, BELT, "bridge")));
    }

    private static JSONObject modifierRow(String id, String lines, String name) throws Exception {
        return new JSONObject().put("id", id).put("affix", "prefix").put("scopes", "hull_item").put("lines", lines).put("name", name);
    }

    private static JSONObject biomeRow(String modifierId, String biomeId, String item) throws Exception {
        return new JSONObject().put("modifier", modifierId).put("biome", biomeId).put("item", item);
    }

    private static ItemDefinition definition(String id, HullItemType kind) {
        return TestItemDefinition.definition(id, kind).prefixes(HULL_PREFIX).build();
    }

    private static RewardContext context(String centreBiomeId, Predicate<String> biomeOpen) {
        return new RewardContext(1, null, centreBiomeId, biomeOpen, definition -> true, itemId -> true, LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(1)));
    }

    @Test
    void aBiomeItemTakesTheCommandCentresBiomeWhenItHasAModifierForThePart() throws Exception {
        registerBiomeFixture();
        Random random = new Random(4L);
        for (int roll = 0; roll < 20; roll++) {
            assertEquals(BELT, OfficerRewardPool.biomeFor(ItemDefinitions.get(BRIDGE), context(BELT, biomeId -> false), random));
        }
    }

    @Test
    void otherwiseABiomeItemTakesARandomOpenBiome() throws Exception {
        registerBiomeFixture();
        Set<String> biomes = new HashSet<>();
        Random random = new Random(4L);
        for (int roll = 0; roll < 40; roll++) {
            biomes.add(OfficerRewardPool.biomeFor(ItemDefinitions.get(BRIDGE), context("normal", biomeId -> true), random));
        }

        assertEquals(Set.of(RIFT, BELT), biomes);
        assertEquals(RIFT, OfficerRewardPool.biomeFor(ItemDefinitions.get(BRIDGE), context(null, RIFT::equals), random));
    }

    @Test
    void aPartWithNoOpenBiomeModifierHasNoBiomeItem() throws Exception {
        registerBiomeFixture();
        Random random = new Random(4L);

        assertNull(OfficerRewardPool.biomeFor(ItemDefinitions.get(EMITTER), context(RIFT, biomeId -> true), random));
        assertNull(OfficerRewardPool.biomeFor(ItemDefinitions.get(BRIDGE), context(null, biomeId -> false), random));
    }

    @Test
    void theRarerOfTwoItemsIsTheOneLessLikelyToBeDrawn() {
        CarriedItem common = CarriedItem.of(RewardKind.ENGRAM, "common_engram");
        CarriedItem rare = CarriedItem.of(RewardKind.ENGRAM, "rare_engram");
        CarriedItem doctrine = CarriedItem.of(RewardKind.DOCTRINE_ARCHIVE, "doctrine");
        Map<RewardKind, List<RewardCandidate>> candidates = Map.of(
                RewardKind.ENGRAM, List.of(new RewardCandidate(common, 9f), new RewardCandidate(rare, 1f)),
                RewardKind.DOCTRINE_ARCHIVE, List.of(new RewardCandidate(doctrine, 1f)));
        Map<RewardKind, Float> shares = Map.of(RewardKind.ENGRAM, 90f, RewardKind.DOCTRINE_ARCHIVE, 1f);

        assertEquals(rare, OfficerRewardPool.rarer(common, rare, candidates, shares));
        assertEquals(rare, OfficerRewardPool.rarer(rare, common, candidates, shares));
        assertEquals(doctrine, OfficerRewardPool.rarer(rare, doctrine, candidates, shares));
        assertEquals(common, OfficerRewardPool.rarer(common, common, candidates, shares));
    }
}
