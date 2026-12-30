package exiledsector.items.starchart;

import exiledsector.TestCsv;
import exiledsector.TestSaves;
import exiledsector.i18n.StyledText;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.StarChartCorruption;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.loot.DropType;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.effect.ChartPrefixRewards;
import exiledsector.ProjectFiles;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.ScaleContext;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartTest {

    private static final String SINGLE = "star_chart";
    private static final String BINARY = "star_chart";
    private static final String UNGATED = StarChartFixtures.TEST_FIXED;

    @BeforeEach
    void setUp() throws Exception {
        ItemFixtures.registerShippedItems();
        TestImplicits.loadSections(HullItemRows.shippedRows(ItemImplicits.dataPath()));
        StarChartFixtures.registerShipped();
    }

    private static Set<String> modifierIds(Item item) {
        Set<String> ids = new HashSet<>();
        item.explicits().forEach(modifier -> ids.add(modifier.modifierId()));
        return ids;
    }

    @Test
    void aChartNeverRollsMoreThanOneModifierThatCripplesShieldsArmourOrPhase() {
        Set<String> crippling = Set.of("CHART_UNSHIELDED_SHIELD_DAMAGE_TAKEN_PERCENT", "CHART_PHASELOCKED_PHASE_ACTIVATION_COST_PERCENT",
                "CHART_ARMOR_PERCENT");
        crippling.forEach(modifierId -> assertEquals(Set.of("crippled_defense"), ItemModifiers.exclusiveGroups(modifierId)));
        ItemDefinition single = ItemDefinitions.get(SINGLE);
        boolean rolledOne = false;
        for (long seed = 0; seed < 1000; seed++) {
            List<RolledModifier> rolled = ItemRoller.rollPastLimits(single, seed, StarChart.HIGHEST_DROP_TIER,
                    StarChartCorruption.EXPANDED_MODIFIERS, StarChartCorruption.EXPANDED_PER_SIDE);
            long cripplingCount = rolled.stream().filter(modifier -> crippling.contains(modifier.modifierId())).count();

            assertTrue(cripplingCount <= 1, "seed " + seed);
            rolledOne |= cripplingCount == 1;
        }
        assertTrue(rolledOne);
    }

    @Test
    void everyNodeOrAuraGrantingLineNamesARealNodeOrHullItem() throws Exception {
        RealSkillData.load();
        try (TestGame game = TestGame.open()) {
            game.settings();
            List<ChartModifier> granting = List.of(ChartModifier.values()).stream().filter(modifier -> !modifier.detailLines().isEmpty()).toList();

            assertFalse(granting.isEmpty());
            for (ChartModifier modifier : ChartModifier.values()) {
                assertEquals(granting.contains(modifier), modifier.detailTitle() != null, modifier.name());
            }
        }
    }

    @Test
    void theCodecRoundTripsTierQualityCorruptionAndChangedImplicits() {
        StarChart chart = StarChartFixtures.chart(SINGLE, 21L, 6);
        chart.applyTraits(new ItemTraits(6, 12, CorruptionOutcome.VALUES_RANDOMISED, null));

        String encoded = ItemData.of(chart).encode();
        ItemData decoded = ItemData.parse(encoded);
        StarChart restored = (StarChart) decoded.preview();

        assertTrue(encoded.contains("\"t\":6") && encoded.contains("\"q\":12") && encoded.contains("\"c\":\"VALUES_RANDOMISED\""), encoded);
        assertEquals(6, restored.tier());
        assertEquals(12, restored.quantity());
        assertEquals(CorruptionOutcome.VALUES_RANDOMISED, restored.corruption());
        assertEquals(chart.explicits(), restored.explicits());
        assertEquals(chart.implicits(), restored.implicits());
        assertEquals(chart.name(), restored.name());
    }

    @Test
    void aSavedChartStoreLoadsBackUnderStableAliases() {
        ItemStore store = ItemStore.forStarCharts();
        Item chart = store.add(ItemData.rolled(ItemDefinitions.get(BINARY), 77L, ItemRoll.atTier(8)));
        chart.corrupt(CorruptionOutcome.NOTHING);

        String xml = TestSaves.withItemAliases().toXML(store);
        ItemStore loaded = (ItemStore) TestSaves.withItemAliases().fromXML(xml);
        Item restored = loaded.owned().get(0);

        assertTrue(xml.contains("<exiledSector.StarChart>") && xml.contains("<tier>8</tier>"), xml);
        assertFalse(xml.contains("exiledsector.items"), xml);
        assertInstanceOf(StarChart.class, restored);
        assertEquals(8, restored.tier());
        assertTrue(restored.corrupted());
        assertTrue(loaded.holdsStarCharts());
        assertEquals(chart.explicits(), restored.explicits());
        assertEquals(chart.implicits(), restored.implicits());
    }

    @Test
    void chartsNeverRollAnomalyLinesAndAnOldChartCarryingThemStillLoadsWithoutAnAnomaly() {
        Set<String> removed = Set.of("CHART_BREACH_CHANCE", "HYBRID_CHART_BREACH_GROWTH", "HYBRID_CHART_BREACH_CACHES", "HYBRID_CHART_BREACH_CORE",
                "CHART_ASTEROID_STORM_CHANCE", "CHART_MAGNETIC_STORM_CHANCE", "CHART_STELLAR_FLARES_CHANCE", "CHART_FORGE_PROGRAMS");
        for (long seed = 0; seed < 200; seed++) {
            StarChart chart = StarChartFixtures.chart(SINGLE, seed, 12);
            assertTrue(modifierIds(chart).stream().noneMatch(removed::contains), "seed " + seed + ": " + modifierIds(chart));
            assertEquals(List.of(), ChartGenContext.from(chart).forcedAnomalies());
        }

        List<RolledModifier> oldExplicits = List.of(
                new RolledModifier("HYBRID_CHART_BREACH_GROWTH", ModifierSlot.PREFIX,
                        List.of(new RolledLine("CHART_BREACH_CHANCE", 100f), new RolledLine("CHART_BREACH_GROWTH_PERCENT", 30f))),
                new RolledModifier("CHART_ASTEROID_STORM_CHANCE", ModifierSlot.SUFFIX, List.of(new RolledLine("CHART_ASTEROID_STORM_CHANCE", 100f))));
        Item oldChart = Item.create(null, SINGLE, 4L, oldExplicits, ItemTraits.ofTier(6));
        Item loaded = TestSaves.roundTrip(TestSaves.withItemAliases(), oldChart);
        ChartGenContext context = ChartGenContext.from(loaded);
        List<String> lines = loaded.effectLines(false).stream().map(StyledText::plain).toList();

        assertInstanceOf(StarChart.class, loaded);
        assertEquals(List.of(), context.forcedAnomalies());
        assertEquals(1f, context.anomalyMult(SpatialBreach.GROWTH_KEY));
        assertEquals(1, lines.size(), lines.toString());
        assertTrue(lines.get(0).contains("Unreadable modifier"), lines.toString());
    }

    @Test
    void aChartWhoseDefinitionGoesMissingKeepsItsTierUntilItReturns() throws Exception {
        ItemStore store = ItemStore.forStarCharts();
        store.add(ItemData.rolled(ItemDefinitions.get(BINARY), 77L, ItemRoll.atTier(8)));
        String xml = TestSaves.withItemAliases().toXML(store);

        StarChartFixtures.clear();
        Item unresolved = ((ItemStore) TestSaves.withItemAliases().fromXML(xml)).owned().get(0);
        assertInstanceOf(UnresolvedItem.class, unresolved);
        String resaved = TestSaves.withItemAliases().toXML(unresolved);
        assertTrue(resaved.contains("<chartTier>8</chartTier>"), resaved);

        try {
            StarChartFixtures.registerShipped();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        Item restored = (Item) TestSaves.withItemAliases().fromXML(resaved);
        assertInstanceOf(StarChart.class, restored);
        assertEquals(8, restored.tier());
    }

    @Test
    void aRollWhoseModifierLeftThePoolFallsBackToTheCatalogueOrIsDroppedAndFlagged() throws Exception {
        TestCsv.load("id", ChartPrefixRewards.PATH, ProjectFiles.csvRows(ChartPrefixRewards.PATH), ChartPrefixRewards::load);
        List<RolledModifier> movedExplicits = List.of(new RolledModifier("CHART_BOSS_SIZE_PERCENT", ModifierSlot.PREFIX,
                List.of(new RolledLine("CHART_BOSS_SIZE_PERCENT", 100f))));
        StarChart moved = (StarChart) Item.create(null, UNGATED, 4L, movedExplicits, ItemTraits.ofTier(12));
        ChartGenContext movedContext = ChartGenContext.from(moved);

        assertNull(moved.definition().poolEntryFor("CHART_BOSS_SIZE_PERCENT"));
        float catalogueBossSize = ItemModifiers.get("CHART_BOSS_SIZE_PERCENT").line().valueFor(100f, ScaleContext.ofTier(12));
        float starChartReward = ChartPrefixRewards.rewards("CHART_BOSS_SIZE_PERCENT", 12).stream()
                .filter(reward -> reward.effect() == ChartModifier.CHART_STAR_CHART_PERCENT).map(AppliedEffect::value).reduce(0f, Float::sum);
        assertEquals(ChartTier.fallback(12).bossSize() + catalogueBossSize, movedContext.adjust(ChartTier.fallback(12)).bossSize(), 0.01f);
        assertEquals(starChartReward, movedContext.dropPercent(DropType.STAR_CHART), 0.01f);
        assertTrue(moved.effectLines(false).get(0).plain().contains(Math.round(catalogueBossSize) + "%"), moved.effectLines(false).toString());

        List<RolledModifier> orphanExplicits = List.of(new RolledModifier("CHART_REMOVED_MODIFIER", ModifierSlot.SUFFIX,
                List.of(new RolledLine("CHART_EXTRA_FLEETS", 73f))));
        StarChart orphaned = (StarChart) Item.create(null, SINGLE, 4L, orphanExplicits, ItemTraits.ofTier(6));
        ChartGenContext orphanContext = ChartGenContext.from(orphaned);
        List<String> orphanLines = orphaned.effectLines(false).stream().map(StyledText::plain).toList();

        assertEquals(0, orphanContext.extraFleets());
        assertEquals(1, orphanLines.size(), orphanLines.toString());
        assertTrue(orphanLines.get(0).contains("Unreadable modifier"), orphanLines.toString());
        assertFalse(orphanLines.get(0).contains("73"), orphanLines.toString());

        ItemDefinition hullDefinition = ItemDefinitions.ofType(ItemType.HULL_ITEM).stream().filter(definition -> !definition.unique()).findFirst().orElseThrow();
        RolledLine hullLine = new RolledLine("HULL_MULT", 73f);
        RolledLine armorLine = new RolledLine("ARMOR_FLAT", 7f);
        Item hullItem = Item.create(null, hullDefinition.id(), 4L, List.of(new RolledModifier("NOT_IN_ANY_POOL", ModifierSlot.PREFIX,
                List.of(hullLine, armorLine))));
        assertEquals(List.of(hullLine.description(ItemEffects.SKILL_EFFECTS, null).plain(), armorLine.description(ItemEffects.SKILL_EFFECTS, null).plain()),
                hullItem.effectLines(false).stream().map(StyledText::plain).toList(), "hull items keep showing their rolled values");
    }
}
