package exiledsector.items.drop;

import exiledsector.TestCsv;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemKind;
import exiledsector.items.hull.HullUpgradePoints;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.items.schematic.ShipSchematic;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetLoss;
import exiledsector.loot.FleetLootRules;
import exiledsector.loot.Loot;
import exiledsector.loot.LootMultipliers;
import exiledsector.skills.skilleffect.logistics.FoundItemQuantity;
import exiledsector.testkit.TestLuna;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

import static exiledsector.items.HullItemRows.MILITARY_PREFIXES;
import static exiledsector.items.HullItemRows.MILITARY_SUFFIXES;
import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.uniqueRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleItemDropsTest {

    private static final String FULL_BRIDGE = "bridge_full";
    private static final String THIN_BRIDGE = "bridge_thin";
    private static final String FULL_REACTOR = "reactor_full";
    private static final String HULL_RELIC = "hull_relic";
    private static final float LEVEL_ONE_SHARE = 0.5f;
    private static final int HULL_ITEMS_PER_THOUSAND_DP = 6;
    private static final int SCHEMATICS_PER_THOUSAND_DP = 1;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(FULL_BRIDGE, "bridge", MILITARY_PREFIXES, MILITARY_SUFFIXES))
                .put(row(THIN_BRIDGE, "bridge", "HULL_PERCENT:4:6"))
                .put(row(FULL_REACTOR, "reactor", MILITARY_PREFIXES, MILITARY_SUFFIXES))
                .put(uniqueRow(HULL_RELIC, "weapon_mount", "HULL_PERCENT:4:6")));
        TestCsv.load("drop", BattleLootRates.DATA_PATH, new JSONArray()
                .put(rateRow("hull_item", "0.6", "linear"))
                .put(rateRow("refit_schematic", "0.1", "linear"))
                .put(rateRow("master_schematic", "0.1", "linear")), BattleLootRates::load);
    }

    private static JSONObject rateRow(String drop, String rate, String curve) throws Exception {
        return new JSONObject().put("drop", drop).put("per_100_dp", rate).put("curve", curve);
    }

    private static FleetLoss source(float deploymentPoints) {
        return source(deploymentPoints, ItemChances.BASE);
    }

    private static FleetLoss source(float deploymentPoints, ItemChances chances) {
        return new FleetLoss(deploymentPoints, 1f, 0f, rules(chances, true), 1f);
    }

    private static FleetLootRules rules(ItemChances chances, boolean ownLedger) {
        FleetLootRules.Kind kind = ownLedger ? FleetLootRules.Kind.OWN_LEDGER : FleetLootRules.Kind.LEVEL_SCALED;
        return new FleetLootRules(kind, new LootMultipliers(chances, CraftingDrops.BASE_RARITY), false);
    }

    private static BattleItemDrops.Battle battle(FleetLoss... sources) {
        return new BattleItemDrops.Battle(List.of(sources), null, LEVEL_ONE_SHARE);
    }

    private static List<BattleItemDrops.Planned> plan(BattleItemDrops.Battle battle) {
        return BattleItemDrops.plan(battle, List.of(), neverLucky(), true);
    }

    private static Random neverLucky() {
        return new Random() {
            @Override
            public float nextFloat() {
                return 0.999f;
            }
        };
    }

    private static Map<BattleItemDrops.Drop, Integer> counts(List<BattleItemDrops.Planned> planned) {
        Map<BattleItemDrops.Drop, Integer> counts = new EnumMap<>(BattleItemDrops.Drop.class);
        planned.forEach(entry -> counts.merge(entry.drop(), 1, Integer::sum));
        return counts;
    }

    private static int hullItems(Map<BattleItemDrops.Drop, Integer> counts) {
        return counts.getOrDefault(BattleItemDrops.Drop.MODS_1, 0) + counts.getOrDefault(BattleItemDrops.Drop.MODS_2, 0);
    }

    @Test
    void aShipsTreeBoostsItsTwoModifierShareOnceMoreForEachDoublingStepOfNodes() {
        assertEquals(1f, BattleItemDrops.levelBoost(0), 1e-4f);
        assertEquals(2f, BattleItemDrops.levelBoost(BattleItemDrops.NODES_PER_DOUBLING), 1e-4f);
        assertEquals(3f, BattleItemDrops.levelBoost(2f * BattleItemDrops.NODES_PER_DOUBLING), 1e-4f);
        assertEquals(1f, BattleItemDrops.levelBoost(-5), 1e-4f);
    }

    @Test
    void eachRowExpectsDeploymentPointsOverAHundredTimesItsRateAndTheBaseShareOfHullItemsRollTwoModifiers() {
        int twoModifierItems = Math.round(HULL_ITEMS_PER_THOUSAND_DP * BattleItemDrops.BASE_TWO_MODIFIER_SHARE);

        assertEquals(Map.of(BattleItemDrops.Drop.MODS_1, HULL_ITEMS_PER_THOUSAND_DP - twoModifierItems, BattleItemDrops.Drop.MODS_2, twoModifierItems,
                BattleItemDrops.Drop.REFIT_SCHEMATIC, SCHEMATICS_PER_THOUSAND_DP), counts(plan(battle(source(1000f)))));
    }

    static Stream<Arguments> quantitySources() {
        return Stream.of(
                Arguments.of("an elite fleet's item quantity scales its hull items but not its schematics", 1.5f, null, 1.5f, 1f),
                Arguments.of("the player's hull item quantity scales the hull items but not the schematics", 1f, DropType.HULL_ITEM, 2f, 1f),
                Arguments.of("the player's item quantity scales every row including schematics", 1f, DropType.ITEM, 2f, 2f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("quantitySources")
    void aQuantitySourceScalesTheRowsItCovers(String scenario, float fleetItemQuantityMult, DropType playerNodeType,
            float hullItemFactor, float schematicFactor) {
        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            if (playerNodeType != null) {
                found.when(() -> FoundItemQuantity.nodePercent(playerNodeType)).thenReturn(100f);
            }
            Map<BattleItemDrops.Drop, Integer> counts = counts(plan(battle(
                    new FleetLoss(10000f, 1f, 0f, rules(ItemChances.BASE, true), fleetItemQuantityMult))));

            assertEquals(Math.round(10 * HULL_ITEMS_PER_THOUSAND_DP * hullItemFactor), hullItems(counts));
            assertEquals(Math.round(10 * SCHEMATICS_PER_THOUSAND_DP * schematicFactor), counts.get(BattleItemDrops.Drop.REFIT_SCHEMATIC));
        }
    }

    @Test
    void thePlayersHullItemQuantityAddsToTheChartsItemQuantityInsteadOfMultiplyingIt() {
        BattleItemDrops.Battle chartFleet = battle(source(1000f, ItemChances.BASE.plusPercent(DropType.ITEM, 100f)));

        try (MockedStatic<FoundItemQuantity> found = Mockito.mockStatic(FoundItemQuantity.class)) {
            found.when(() -> FoundItemQuantity.nodePercent(DropType.HULL_ITEM)).thenReturn(100f);

            assertEquals(3 * HULL_ITEMS_PER_THOUSAND_DP, hullItems(counts(plan(chartFleet))));
        }
    }

    @Test
    void aBiggerEnemyTreeTurnsMoreHullItemsTwoModifierWithoutDroppingMore() {
        FleetLootRules full = rules(ItemChances.BASE, true);
        Map<BattleItemDrops.Drop, Integer> plain = counts(plan(battle(source(1000f))));
        Map<BattleItemDrops.Drop, Integer> doubled = counts(plan(battle(new FleetLoss(1000f, 1f, BattleItemDrops.NODES_PER_DOUBLING, full, 1f))));
        Map<BattleItemDrops.Drop, Integer> capped = counts(plan(battle(new FleetLoss(1000f, 1f, 2f * BattleItemDrops.NODES_PER_DOUBLING, full, 1f))));

        assertEquals(2 * plain.get(BattleItemDrops.Drop.MODS_2), doubled.get(BattleItemDrops.Drop.MODS_2));
        assertEquals(HULL_ITEMS_PER_THOUSAND_DP, hullItems(doubled));
        assertEquals((int) (HULL_ITEMS_PER_THOUSAND_DP * BattleItemDrops.MAX_TWO_MODIFIER_SHARE), capped.get(BattleItemDrops.Drop.MODS_2));
        assertEquals((int) (HULL_ITEMS_PER_THOUSAND_DP * (1f - BattleItemDrops.MAX_TWO_MODIFIER_SHARE)), capped.get(BattleItemDrops.Drop.MODS_1));
    }

    @Test
    void theFleetsItemQuantityAndLevelScaledShareScaleItsDrops() {
        assertEquals(2 * HULL_ITEMS_PER_THOUSAND_DP, hullItems(counts(plan(battle(
                new FleetLoss(1000f, 1f, 0f, rules(ItemChances.BASE.plusPercent(DropType.ITEM, 100f), true), 1f))))));
        assertEquals(Math.round(HULL_ITEMS_PER_THOUSAND_DP * LEVEL_ONE_SHARE), hullItems(counts(plan(battle(
                new FleetLoss(1000f, 1f, 0f, rules(ItemChances.BASE, false), 1f))))));
        assertEquals(HULL_ITEMS_PER_THOUSAND_DP, hullItems(counts(plan(battle(
                new FleetLoss(1000f, 1f, 0f, rules(ItemChances.BASE, true), 1f))))));
    }

    @Test
    void severalSourcesAddUpAndTheGeneralChanceScalesEveryRow() {
        BattleItemDrops.Battle twoFleets = battle(source(400f, ItemChances.atShare(2f)), source(200f));

        assertEquals(HULL_ITEMS_PER_THOUSAND_DP, hullItems(counts(plan(twoFleets))));
    }

    @Test
    void aSectionsQuantityAddsItemsOfThatSectionOnTopOfTheHullItemRoll() {
        ItemChances bridgeBonus = ItemChances.BASE.plusPercent(DropType.BRIDGE, 100f);
        List<ItemKind> kindsWithBasics = List.of(ItemKind.BRIDGE, ItemKind.REACTOR);
        List<BattleItemDrops.Planned> planned = BattleItemDrops.plan(battle(source(2000f, bridgeBonus)), kindsWithBasics, neverLucky(), true);

        long targeted = planned.stream().filter(entry -> entry.kind() != null).count();
        int untargeted = hullItems(counts(planned.stream().filter(entry -> entry.kind() == null).toList()));
        assertTrue(planned.stream().filter(entry -> entry.kind() != null).allMatch(entry -> entry.kind() == ItemKind.BRIDGE));
        assertEquals(2 * HULL_ITEMS_PER_THOUSAND_DP, untargeted);
        assertEquals(untargeted / kindsWithBasics.size(), targeted);
    }

    @Test
    void aDiminishingRowSlowsPastTheKneeOfTheWholeBattleAndSharesThatAcrossItsFleets() throws Exception {
        TestCsv.load("drop", BattleLootRates.DATA_PATH, new JSONArray().put(rateRow("hull_item", "0.6", "diminishing")), BattleLootRates::load);
        Map<BattleItemDrops.Drop, Integer> oneFleet = counts(plan(battle(source(12000f))));

        assertTrue(hullItems(oneFleet) < 12 * HULL_ITEMS_PER_THOUSAND_DP, oneFleet.toString());
        assertEquals(oneFleet, counts(plan(battle(source(6000f), source(6000f)))));
    }

    @Test
    void onlyTheHullItemsAnOverchargingFleetDropsAreOvercharged() {
        FleetLoss overcharging = new FleetLoss(1000f, 1f, 0f, rules(ItemChances.BASE, true).overchargingHullItems(), 1f);

        List<BattleItemDrops.Planned> planned = plan(battle(source(1000f), overcharging));

        List<BattleItemDrops.Planned> overchargedItems = planned.stream().filter(BattleItemDrops.Planned::overcharged).toList();
        assertFalse(overchargedItems.isEmpty());
        assertEquals(counts(overchargedItems), counts(planned.stream().filter(entry -> !entry.overcharged()).toList()));
    }

    @Test
    void aForcedModifierCountRollsExactlyThatManyModifiersAndSurvivesTheCargoRoundTrip() {
        ItemDefinition fullBridge = ItemDefinitions.get(FULL_BRIDGE);
        for (int modifierCount = 1; modifierCount <= 4; modifierCount++) {
            for (long seed = 0; seed < 50; seed++) {
                ItemData rolled = ItemData.rolled(fullBridge, seed, ItemRoll.withModifierCount(modifierCount));

                assertEquals(modifierCount, rolled.explicits().size());
                assertEquals(rolled.explicits(), ItemData.of(rolled.toSpecialItem()).explicits());
            }
        }
        assertTrue(ItemRoller.canRollModifierCount(ItemDefinitions.get(THIN_BRIDGE), 1));
        assertFalse(ItemRoller.canRollModifierCount(ItemDefinitions.get(THIN_BRIDGE), 2));
        assertFalse(ItemRoller.canRollModifierCount(fullBridge, 5));
        assertFalse(ItemRoller.canRollModifierCount(ItemDefinitions.get(HULL_RELIC), 1));
    }

    @Test
    void aBattleNeverRollsAnItemThatCannotHoldItsModifiersAndUniquesNeedTheirUnlock() {
        BattleItemDrops.Battle bigBattle = new BattleItemDrops.Battle(List.of(source(4000f)), "pirates", LEVEL_ONE_SHARE);
        Random random = new Random(3L);
        int relics = 0;
        int lockedRelics = 0;
        for (int trial = 0; trial < 10; trial++) {
            Loot loot = BattleItemDrops.roll(bigBattle, random, definition -> true, true);
            for (ItemData item : loot.items()) {
                relics += HULL_RELIC.equals(item.definitionId()) ? 1 : 0;
                assertFalse(THIN_BRIDGE.equals(item.definitionId()) && item.explicits().size() > 1, item.toString());
            }
            for (ItemData item : BattleItemDrops.roll(bigBattle, random, definition -> false, true).items()) {
                lockedRelics += HULL_RELIC.equals(item.definitionId()) ? 1 : 0;
            }
        }

        assertTrue(relics > 0);
        assertEquals(0, lockedRelics);
    }

    @Test
    void aBattleWithNoLossesDropsNothing() {
        assertEquals(Loot.NONE, BattleItemDrops.roll(battle(), new Random(1L), definition -> true, true));
    }

    @Test
    void noRefitSchematicDropsFromBattlesWhileStarChartProgressIsOn() {
        HullUpgradePoints.install();
        usePoints(HullUpgradesSetting.STAR_CHART_PROGRESS);
        assertEquals(Map.of(), schematicTiersDropped(200));

        usePoints(HullUpgradesSetting.REFIT_SCHEMATICS);
        assertFalse(schematicTiersDropped(200).isEmpty());
    }

    private static void usePoints(String pointsOption) {
        try (TestLuna luna = new TestLuna()) {
            luna.set(HullUpgradesSetting.POINTS_FIELD_ID, pointsOption);
            HullUpgradesSetting.reloadSettings();
        }
    }

    @Test
    void schematicsOnlyDropWhileTheyAreRequired() {
        BattleItemDrops.Battle battle = battle(source(1000f));

        assertNull(counts(plan(battle)).get(BattleItemDrops.Drop.MASTER_SCHEMATIC));

        MasterSchematic.requiredWhen(() -> true);
        assertEquals(1, counts(plan(battle)).get(BattleItemDrops.Drop.MASTER_SCHEMATIC));
    }

    @Test
    void beforeSectionsOpenABattleDropsMasterSchematicsAndNothingElse() {
        MasterSchematic.requiredWhen(() -> true);
        BattleItemDrops.Battle battle = battle(source(1000f));

        Map<BattleItemDrops.Drop, Integer> closed = counts(BattleItemDrops.plan(battle, List.of(), neverLucky(), false));

        assertEquals(Map.of(BattleItemDrops.Drop.MASTER_SCHEMATIC, 1), closed);
        Loot loot = BattleItemDrops.roll(battle, neverLucky(),
                definition -> true, false);
        assertEquals(List.of(MasterSchematic.INSTANCE), loot.schematics());
        assertTrue(loot.items().isEmpty());
    }

    private static Map<RefitSchematic, Integer> schematicTiersDropped(int battles) {
        BattleItemDrops.Battle battle = battle(source(2000f));
        Random random = new Random(5L);
        Map<RefitSchematic, Integer> tierCounts = new EnumMap<>(RefitSchematic.class);
        for (int trial = 0; trial < battles; trial++) {
            for (ShipSchematic upgrade : BattleItemDrops.roll(battle, random, definition -> true, true).schematics()) {
                if (upgrade instanceof RefitSchematic schematic) {
                    tierCounts.merge(schematic, 1, Integer::sum);
                }
            }
        }
        return tierCounts;
    }

    @Test
    void rarityLeavesHowManyItemsABattleDropsUnchanged() {
        List<BattleItemDrops.Planned> plain = plan(battle(source(10000f)));
        List<BattleItemDrops.Planned> rarer = plan(battle(source(10000f, ItemChances.BASE.plusRarityPercent(DropType.ITEM, 100f))));

        assertEquals(counts(plain), counts(rarer));
    }

    static Stream<Arguments> uniqueShares() {
        return Stream.of(
                Arguments.of("no rarity leaves the base share", DropType.ITEM, 0f, DropType.HULL_ITEM, 1f),
                Arguments.of("item rarity raises it", DropType.ITEM, 100f, DropType.HULL_ITEM, 2f),
                Arguments.of("enough item rarity makes every hull item unique", DropType.ITEM, 2000f, DropType.HULL_ITEM,
                        1f / BattleItemDrops.BASE_UNIQUE_SHARE),
                Arguments.of("hull item rarity raises it", DropType.HULL_ITEM, 100f, DropType.HULL_ITEM, 2f),
                Arguments.of("subroutine rarity leaves it", DropType.SUBROUTINE, 100f, DropType.HULL_ITEM, 1f),
                Arguments.of("a section's rarity raises that section's share", DropType.WEAPON_MOUNT, 100f, DropType.WEAPON_MOUNT, 2f),
                Arguments.of("a section's rarity leaves other sections", DropType.WEAPON_MOUNT, 100f, DropType.REACTOR, 1f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("uniqueShares")
    void aBattlesUniqueShareIsItsBaseShareRaisedByTheRarityOnItsChain(String scenario, DropType rarityType, float rarityPercent,
            DropType queriedType, float expectedMultiple) {
        BattleItemDrops.Battle battle = battle(source(1000f, ItemChances.BASE.plusRarityPercent(rarityType, rarityPercent)));

        assertEquals(expectedMultiple * BattleItemDrops.BASE_UNIQUE_SHARE, BattleItemDrops.uniqueChance(battle, queriedType), 1e-6f);
    }

    @Test
    void fleetsShareTheBattlesUniqueChanceByHowManyHullItemsEachDrops() {
        FleetLoss rarer = source(1000f, ItemChances.BASE.plusRarityPercent(DropType.ITEM, 100f));
        FleetLoss moreItems = source(1000f, ItemChances.BASE.plusPercent(DropType.HULL_ITEM, 100f));

        assertEquals((2f * BattleItemDrops.BASE_UNIQUE_SHARE + BattleItemDrops.BASE_UNIQUE_SHARE) / 2f, BattleItemDrops.uniqueChance(battle(rarer, source(1000f)), DropType.HULL_ITEM), 1e-6f);
        assertEquals((2f * BattleItemDrops.BASE_UNIQUE_SHARE + 2f * BattleItemDrops.BASE_UNIQUE_SHARE) / 3f, BattleItemDrops.uniqueChance(battle(rarer, moreItems), DropType.HULL_ITEM), 1e-6f);
    }

    @Test
    void aHullItemThatRollsUniqueDropsAsACommonWhenNoUniqueFits() {
        ItemChances alwaysUnique = ItemChances.BASE.plusRarityPercent(DropType.ITEM, 2000f).plusPercent(DropType.BRIDGE, 100f);
        BattleItemDrops.Battle battle = battle(source(2000f, alwaysUnique));
        long planned = BattleItemDrops.plan(battle, DroppableDefinitions.hullItemKindsWithBasics(), neverLucky(), true).stream()
                .filter(entry -> entry.drop().modifierCount() > 0).count();

        List<ItemData> unlocked = BattleItemDrops.roll(battle, neverLucky(), definition -> true, true).items();
        List<ItemData> locked = BattleItemDrops.roll(battle, neverLucky(), definition -> false, true).items();

        assertEquals(planned, unlocked.size());
        assertEquals(planned, locked.size());
        assertTrue(locked.stream().noneMatch(item -> item.definition().unique()));
        assertTrue(unlocked.stream().anyMatch(item -> item.definition().kind() == ItemKind.BRIDGE));
        assertTrue(unlocked.stream().filter(item -> item.definition().kind() == ItemKind.BRIDGE).noneMatch(item -> item.definition().unique()));
        assertTrue(unlocked.stream().filter(item -> item.definition().kind() != ItemKind.BRIDGE).allMatch(item -> HULL_RELIC.equals(item.definitionId())));
    }

    @Test
    void schematicsReadTheSchematicNodeAndNotTheHullItemNode() {
        MasterSchematic.requiredWhen(() -> true);
        Map<BattleItemDrops.Drop, Integer> plain = counts(plan(battle(source(10000f))));
        Map<BattleItemDrops.Drop, Integer> moreSchematics = counts(plan(battle(source(10000f, ItemChances.BASE.plusPercent(DropType.SCHEMATIC, 100f)))));
        Map<BattleItemDrops.Drop, Integer> moreHullItems = counts(plan(battle(source(10000f, ItemChances.BASE.plusPercent(DropType.HULL_ITEM, 100f)))));

        assertTrue(moreSchematics.get(BattleItemDrops.Drop.REFIT_SCHEMATIC) > plain.get(BattleItemDrops.Drop.REFIT_SCHEMATIC));
        assertTrue(moreSchematics.get(BattleItemDrops.Drop.MASTER_SCHEMATIC) > plain.get(BattleItemDrops.Drop.MASTER_SCHEMATIC));
        assertEquals(plain.get(BattleItemDrops.Drop.MODS_1), moreSchematics.get(BattleItemDrops.Drop.MODS_1));
        assertEquals(plain.get(BattleItemDrops.Drop.REFIT_SCHEMATIC), moreHullItems.get(BattleItemDrops.Drop.REFIT_SCHEMATIC));
        assertEquals(plain.get(BattleItemDrops.Drop.MASTER_SCHEMATIC), moreHullItems.get(BattleItemDrops.Drop.MASTER_SCHEMATIC));
    }

    @Test
    void aDroppedHullItemRollsOneOrTwoModifiersWhateverTheSiteRarity() {
        ItemDefinition fullBridge = ItemDefinitions.get(FULL_BRIDGE);
        for (long seed = 0; seed < 4000; seed++) {
            ItemData dropped = ItemData.rolled(fullBridge, seed, ItemRoll.dropAtRarity(1f));
            assertEquals(dropped, ItemData.rolled(fullBridge, seed, ItemRoll.dropAtRarity(2f)));
            assertTrue(dropped.explicits().size() == 1 || dropped.explicits().size() == 2, dropped.toString());
        }
    }
}
