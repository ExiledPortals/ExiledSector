package exiledsector.items.drop;

import com.fs.starfarer.api.Global;
import exiledsector.ProjectFiles;
import exiledsector.charts.StarChartSettings;
import exiledsector.items.unlocked.UnlockedItemsSettings;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.TestCsv;
import exiledsector.compat.SalvageSiteCompat;
import exiledsector.items.HullItemRows;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemUnlock;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.HullItemType;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.loot.DropType;
import exiledsector.loot.Loot;
import exiledsector.loot.LootMultipliers;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.items.HullItemRows.MILITARY;
import static exiledsector.items.HullItemRows.MILITARY_PREFIXES;
import static exiledsector.items.HullItemRows.MILITARY_SUFFIXES;
import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.uniqueRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SalvageSiteDropsTest {

    private static final int TRIALS = 20000;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(MILITARY, HullItemRows.MILITARY_SECTION, MILITARY_PREFIXES, MILITARY_SUFFIXES))
                .put(ItemFixtures.subroutineRow("relic", SubroutineKind.UNIQUE).put("unique", "true")));
        SalvageSiteDrops.register(new JSONArray()
                .put(new JSONObject().put("site", "probe").put("chances", "0.5").put("hullItemUniqueChance", "0"))
                .put(new JSONObject().put("site", "station").put("chances", "1;0.6;0.3").put("hullItemUniqueChance", "0.19").put("subroutineUniqueChance", "0.19"))
                .put(new JSONObject().put("site", "research").put("chances", "1;0.6;0.3").put("hullItemUniqueChance", "0").put("feedstockMin", "20").put("feedstockMax", "30"))
                .put(new JSONObject().put("site", "broken").put("chances", "lots").put("hullItemUniqueChance", "0")));
        TestCsv.load("item", CraftingDrops.DATA_PATH, ProjectFiles.csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
    }

    private static double share(String site, float mult, java.util.function.Predicate<List<ItemData>> test) {
        return share(site, mult, definition -> true, test);
    }

    private static double share(String site, float mult, java.util.function.Predicate<ItemDefinition> uniqueAllowed,
                                java.util.function.Predicate<List<ItemData>> test) {
        Random random = new Random(11L);
        int hits = 0;
        for (int i = 0; i < TRIALS; i++) {
            if (test.test(SalvageSiteDrops.roll(site, random, ItemChances.atShare(mult), uniqueAllowed))) {
                hits++;
            }
        }
        return hits / (double) TRIALS;
    }

    private static double basicShare(String site, float mult, java.util.function.Predicate<List<ItemData>> test) {
        Random random = new Random(11L);
        int hits = 0;
        for (int i = 0; i < TRIALS; i++) {
            if (test.test(rollSectionItemLoot(site, random, ItemChances.atShare(mult)).items())) {
                hits++;
            }
        }
        return hits / (double) TRIALS;
    }

    private static long basics(List<ItemData> items) {
        return items.stream().filter(item -> MILITARY.equals(item.definitionId())).count();
    }

    @Test
    void eachExtraNeedsThePreviousToLandAndHullItemsKeepTheirSalvageShareOfEachItem() {
        double kept = SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE;
        double lost = 1 - kept;
        assertEquals(0.5 * kept, basicShare("probe", 1f, items -> basics(items) >= 1), 0.02);
        assertEquals(1 - (0.4 * lost + 0.42 * lost * lost + 0.18 * lost * lost * lost), basicShare("station", 1f, items -> basics(items) >= 1), 0.02);
        assertEquals(0.42 * kept * kept + 0.18 * (3 * kept * kept * lost + kept * kept * kept), basicShare("station", 1f, items -> basics(items) >= 2), 0.02);
        assertEquals(0.18 * kept * kept * kept, basicShare("station", 1f, items -> basics(items) >= 3), 0.01);
        assertEquals(0.0, basicShare("station", 1f, items -> basics(items) >= 4), 0.0);
    }

    @Test
    void uniquesRollSeparatelyAndOnlyWhereTheSiteAllowsThem() {
        assertEquals(0.19, share("station", 1f, items -> items.stream().anyMatch(item -> "relic".equals(item.definitionId()))), 0.02);
        assertEquals(0.0, share("probe", 1f, items -> items.stream().anyMatch(item -> "relic".equals(item.definitionId()))), 0.0);
    }

    @Test
    void aUniqueSubroutineReadsTheIncreasedQuantityOfSubroutines() {
        ItemChances moreSubroutines = ItemChances.BASE.plusPercent(DropType.SUBROUTINE, 100f);
        Random random = new Random(11L);
        int relics = 0;
        for (int i = 0; i < TRIALS; i++) {
            if (SalvageSiteDrops.roll("station", random, moreSubroutines, definition -> true).stream().anyMatch(item -> "relic".equals(item.definitionId()))) {
                relics++;
            }
        }

        assertEquals(0.38, relics / (double) TRIALS, 0.02);
    }

    private static double hullItemsPerSite(String site, ItemChances chances, java.util.function.Predicate<ItemData> counted) {
        Random random = new Random(11L);
        long found = 0;
        for (int i = 0; i < TRIALS; i++) {
            found += SectionItemDrops.rollSectionItemLoot(site, random, chances, definition -> true).items().stream().filter(counted).count();
        }
        return found / (double) TRIALS;
    }

    @Test
    void aSitesHullItemsTurnUniqueAtItsUniqueChanceAndRarityConvertsMoreWithoutAddingAny() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(MILITARY, HullItemRows.MILITARY_SECTION, MILITARY_PREFIXES, MILITARY_SUFFIXES))
                .put(uniqueRow("bridge_relic", "bridge", "HULL_PERCENT:4:6")));
        ItemChances rarer = ItemChances.BASE.plusRarityPercent(DropType.ITEM, 100f);
        double keptHullItems = 1.78 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE;

        assertEquals(0.0, share("station", 1f, items -> items.stream().anyMatch(item -> "bridge_relic".equals(item.definitionId()))), 0.0);
        assertEquals(0.19 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE, hullItemsPerSite("station", ItemChances.BASE, item -> "bridge_relic".equals(item.definitionId())), 0.01);
        assertEquals(0.38 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE, hullItemsPerSite("station", rarer, item -> "bridge_relic".equals(item.definitionId())), 0.01);
        assertEquals(keptHullItems, hullItemsPerSite("station", ItemChances.BASE, item -> true), 0.02);
        assertEquals(keptHullItems, hullItemsPerSite("station", rarer, item -> true), 0.02);
        assertEquals(0.0, hullItemsPerSite("research", rarer, item -> "bridge_relic".equals(item.definitionId())), 0.0);
    }

    @Test
    void aUniqueThatCannotDropYetIsNeverPickedAndTheRollWithoutASectorDropsNoUniques() {
        assertEquals(0.0, share("station", 1f, definition -> false, items -> items.stream().anyMatch(item -> "relic".equals(item.definitionId()))), 0.0);
        Random random = new Random(2L);
        for (int i = 0; i < 200; i++) {
            assertTrue(SalvageSiteDrops.roll("station", random, ItemChances.BASE).stream().noneMatch(item -> "relic".equals(item.definitionId())));
        }
    }

    @Test
    void aChanceMultiplierScalesEveryRoll() {
        assertEquals(0.25 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE, basicShare("probe", 0.5f, items -> !items.isEmpty()), 0.02);
    }

    @Test
    void unknownOrMalformedSitesDropNothing() {
        assertFalse(SalvageSiteDrops.hasRule("broken"));
        assertTrue(SalvageSiteDrops.roll("nowhere", new Random(1L), ItemChances.BASE).isEmpty());
        assertTrue(SalvageSiteDrops.roll(null, new Random(1L), ItemChances.BASE).isEmpty());
    }

    @Test
    void basicDrawsNeverPickAUniqueAndUniqueDrawsOnlyPickUniques() {
        Random random = new Random(5L);
        for (int i = 0; i < 200; i++) {
            assertEquals(MILITARY, DroppableDefinitions.pickBasicOfKind(HullItemType.BRIDGE, random).id());
            assertEquals("relic", DroppableDefinitions.pickUnique(random, definition -> true).id());
        }
    }

    @Test
    void otherModSitesOnlyDropWhileTheSettingIsOnAndNeverOverrideOurOwnRows() throws Exception {
        SalvageSiteDrops.registerOtherMod("other_mod_salvage.csv", new JSONArray()
                .put(new JSONObject().put("site", "rat_abyss_research").put("chances", "1").put("hullItemUniqueChance", "0"))
                .put(new JSONObject().put("site", "probe").put("chances", "1").put("hullItemUniqueChance", "0")));

        try (TestGame game = TestGame.open()) {
            game.luna().set(SalvageSiteCompat.DROPS_FIELD_ID, true);
            assertTrue(SalvageSiteDrops.hasRule("rat_abyss_research"));
            assertEquals(1, rollSectionItemLoot("rat_abyss_research", new Random(1L), ItemChances.BASE).items().size());
            assertEquals(0.5 * SectionItemDrops.SECTION_ITEM_SALVAGE_SHARE, basicShare("probe", 1f, items -> !items.isEmpty()), 0.02);

            game.luna().set(SalvageSiteCompat.DROPS_FIELD_ID, false);
            assertFalse(SalvageSiteDrops.hasRule("rat_abyss_research"));
            assertTrue(rollSectionItemLoot("rat_abyss_research", new Random(1L), ItemChances.BASE).items().isEmpty());
            assertTrue(SalvageSiteDrops.hasRule("probe"));
        }
    }

    private static List<Map<String, Integer>> materials(String site, float mult) {
        Random random = new Random(13L);
        List<Map<String, Integer>> rolls = new java.util.ArrayList<>();
        for (int i = 0; i < TRIALS; i++) {
            rolls.add(SalvageSiteDrops.rollMaterials(site, random, new LootMultipliers(ItemChances.atShare(mult), CraftingDrops.BASE_RARITY)));
        }
        return rolls;
    }

    private static double materialShare(List<Map<String, Integer>> rolls, java.util.function.Predicate<Map<String, Integer>> test) {
        return rolls.stream().filter(test).count() / (double) rolls.size();
    }

    @Test
    void partsDropAlongsideHullItemsWithEachSlotAddingOneToThree() {
        List<Map<String, Integer>> station = materials("station", 1f);
        double average = station.stream().mapToInt(roll -> roll.getOrDefault(ItemDisassembly.FEEDSTOCK_ITEM_ID, 0)).average().orElse(0);

        assertEquals(1.0, materialShare(station, roll -> roll.containsKey(ItemDisassembly.FEEDSTOCK_ITEM_ID)), 0.0);
        assertEquals((1 + 0.6 + 0.3) * 2, average, 0.1);
        assertTrue(station.stream().allMatch(roll -> roll.getOrDefault(ItemDisassembly.FEEDSTOCK_ITEM_ID, 0) <= 9));
        assertEquals(0.5, materialShare(materials("probe", 1f), roll -> roll.containsKey(ItemDisassembly.FEEDSTOCK_ITEM_ID)), 0.02);
        assertEquals(0.25, materialShare(materials("probe", 0.5f), roll -> roll.containsKey(ItemDisassembly.FEEDSTOCK_ITEM_ID)), 0.02);
    }

    @Test
    void aSiteWithAFeedstockRangeRollsWithinItScaledByTheFeedstockBonus() {
        List<Map<String, Integer>> research = materials("research", 1f);
        assertTrue(research.stream().allMatch(roll -> roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID) >= 20 && roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID) <= 30));
        assertEquals(java.util.Set.of(20, 30), java.util.Set.of(
                research.stream().mapToInt(roll -> roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID)).min().orElse(0),
                research.stream().mapToInt(roll -> roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID)).max().orElse(0)));
        assertEquals(25.0, research.stream().mapToInt(roll -> roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID)).average().orElse(0), 0.1);
        double halved = materials("research", 0.5f).stream().mapToInt(roll -> roll.get(ItemDisassembly.FEEDSTOCK_ITEM_ID)).average().orElse(0);
        assertEquals(12.5, halved, 0.1);
    }

    @Test
    void aSitesCraftingItemsComeFromTheDropTableWithoutTheChartOnlyOnes() {
        List<Map<String, Integer>> station = materials("station", 1f);
        double share = SalvageSiteDrops.CRAFTING_ITEM_SALVAGE_SHARE;

        assertEquals(share, averageCraftingItems(station), 0.02);
        assertEquals(0.5 * share, averageCraftingItems(materials("probe", 1f)), 0.02);
        assertEquals(share * dropShare(Nanoswarm.AUGMENTATION.itemId()), averageCount(station, Nanoswarm.AUGMENTATION.itemId()), 0.02);
        assertEquals(share * dropShare(Nanoswarm.CORRUPTION.itemId()), averageCount(station, Nanoswarm.CORRUPTION.itemId()), 0.01);
        assertEquals(share * dropShare(CraftingInhibitor.PREFIX.itemId()), averageCount(station, CraftingInhibitor.PREFIX.itemId()), 0.01);
        assertTrue(station.stream().noneMatch(roll -> roll.keySet().stream().anyMatch(CraftingDrops::chartOnly)));
    }

    @Test
    void aSiteDropsNoCraftingItemsWhileNoSwitchedOnFeatureHasItemsTheyWorkOn() {
        SkillTreeSetting.SWITCH.setForTests(false);
        UnlockedItemsSettings.SWITCH.setForTests(false);
        StarChartSettings.SWITCH.setForTests(false);

        assertEquals(0.0, averageCraftingItems(materials("station", 1f)));

        StarChartSettings.SWITCH.setForTests(true);

        assertTrue(averageCraftingItems(materials("station", 1f)) > 0.0);
    }

    @Test
    void aSitesCraftingRarityMovesItsCraftingItemsTowardRarerOnes() {
        Random random = new Random(19L);
        List<Map<String, Integer>> rarer = new java.util.ArrayList<>();
        for (int i = 0; i < TRIALS; i++) {
            rarer.add(SalvageSiteDrops.rollMaterials("station", random, new LootMultipliers(ItemChances.BASE, 3f)));
        }
        List<Map<String, Integer>> base = materials("station", 1f);

        assertEquals(averageCraftingItems(base), averageCraftingItems(rarer), 0.02);
        assertTrue(averageCount(rarer, Nanoswarm.IMMUTABLE.itemId()) > 1.5 * averageCount(base, Nanoswarm.IMMUTABLE.itemId()));
        assertTrue(averageCount(rarer, Nanoswarm.AUGMENTATION.itemId()) < averageCount(base, Nanoswarm.AUGMENTATION.itemId()));
    }

    @Test
    void aSitesInhibitorsScaleByTheInhibitorNodeAndItsOtherCraftingItemsDoNot() {
        Random random = new Random(23L);
        LootMultipliers moreInhibitors = new LootMultipliers(ItemChances.BASE.plusPercent(DropType.INHIBITOR, 100f), CraftingDrops.BASE_RARITY);
        List<Map<String, Integer>> boosted = new java.util.ArrayList<>();
        for (int i = 0; i < TRIALS; i++) {
            boosted.add(SalvageSiteDrops.rollMaterials("station", random, moreInhibitors));
        }
        List<Map<String, Integer>> plain = materials("station", 1f);

        assertEquals(2 * averageCount(plain, CraftingInhibitor.PREFIX.itemId()), averageCount(boosted, CraftingInhibitor.PREFIX.itemId()), 0.004);
        assertEquals(averageCount(plain, Nanoswarm.AUGMENTATION.itemId()), averageCount(boosted, Nanoswarm.AUGMENTATION.itemId()), 0.02);
    }

    private static double averageCraftingItems(List<Map<String, Integer>> rolls) {
        return rolls.stream().mapToInt(SalvageSiteDropsTest::craftingItemCount).average().orElse(0);
    }

    private static double averageCount(List<Map<String, Integer>> rolls, String itemId) {
        return rolls.stream().mapToInt(roll -> roll.getOrDefault(itemId, 0)).average().orElse(0);
    }

    private static int craftingItemCount(Map<String, Integer> roll) {
        return roll.entrySet().stream().filter(entry -> CraftingDrops.weight(entry.getKey()) > 0f).mapToInt(Map.Entry::getValue).sum();
    }

    private static double dropShare(String itemId) {
        double outsideChartWeight = CraftingDrops.split(CraftingDrops.OUTSIDE_CHARTS, LootMultipliers.NONE).candidates().stream()
                .mapToDouble(CraftingDrops.WeightedDrop::weight).sum();
        return CraftingDrops.weight(itemId) / outsideChartWeight;
    }

    @Test
    void feedstockAndCraftingItemsScaleByTheirOwnNodes() {
        Random random = new Random(17L);
        ItemChances craftingItemsOnly = new ItemChances(Map.of(DropType.FEEDSTOCK, -100f, DropType.CRAFTING_ITEM, 100f), Map.of(), 1f);
        List<Map<String, Integer>> craftingItemOnly = new java.util.ArrayList<>();
        for (int i = 0; i < TRIALS; i++) {
            craftingItemOnly.add(SalvageSiteDrops.rollMaterials("probe", random, new LootMultipliers(craftingItemsOnly, CraftingDrops.BASE_RARITY)));
        }

        assertEquals(0.0, materialShare(craftingItemOnly, roll -> roll.containsKey(ItemDisassembly.FEEDSTOCK_ITEM_ID)), 0.0);
        assertEquals(2 * 0.5 * SalvageSiteDrops.CRAFTING_ITEM_SALVAGE_SHARE, averageCraftingItems(craftingItemOnly), 0.02);
    }

    @Test
    void sitesWithoutARuleDropNoMaterials() {
        assertTrue(SalvageSiteDrops.rollMaterials("nowhere", new Random(1L), LootMultipliers.NONE).isEmpty());
        assertTrue(SalvageSiteDrops.rollMaterials(null, new Random(1L), LootMultipliers.NONE).isEmpty());
    }

    private static Loot rollSectionItemLoot(String siteId, Random random, ItemChances chances) {
        return SectionItemDrops.rollSectionItemLoot(siteId, random, chances, definition -> ItemUnlock.canDrop(definition, Global.getSector()));
    }
}
