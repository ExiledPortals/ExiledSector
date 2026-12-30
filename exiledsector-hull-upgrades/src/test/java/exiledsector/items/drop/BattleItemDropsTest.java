package exiledsector.items.drop;

import exiledsector.TestCsv;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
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
import exiledsector.testkit.TestLuna;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static exiledsector.items.HullItemRows.MILITARY_PREFIXES;
import static exiledsector.items.HullItemRows.MILITARY_SUFFIXES;
import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.uniqueRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BattleItemDropsTest {

    private static final String FULL_BRIDGE = "bridge_full";
    private static final String THIN_BRIDGE = "bridge_thin";
    private static final String FULL_REACTOR = "reactor_full";
    private static final String HULL_RELIC = "hull_relic";
    private static final float LEVEL_ONE_SHARE = 0.5f;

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
    void fleetsShareTheBattlesUniqueChanceByHowManyHullItemsEachDrops() {
        FleetLoss rarer = source(1000f, ItemChances.BASE.plusRarityPercent(DropType.ITEM, 100f));
        FleetLoss moreItems = source(1000f, ItemChances.BASE.plusPercent(DropType.HULL_ITEM, 100f));

        assertEquals((2f * BattleItemDrops.BASE_UNIQUE_SHARE + BattleItemDrops.BASE_UNIQUE_SHARE) / 2f, BattleItemDrops.uniqueChance(battle(rarer, source(1000f)), DropType.HULL_ITEM), 1e-6f);
        assertEquals((2f * BattleItemDrops.BASE_UNIQUE_SHARE + 2f * BattleItemDrops.BASE_UNIQUE_SHARE) / 3f, BattleItemDrops.uniqueChance(battle(rarer, moreItems), DropType.HULL_ITEM), 1e-6f);
    }
}
