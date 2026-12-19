package exiledsector.charts.loot;

import exiledsector.TestCsv;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.subroutine.ModspecCaches;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartFleetSubroutinesTest {

    private static final String CACHE = "test_modspec_cache";
    private static final int TRIALS = 20000;
    private static final float LOOT_DEPLOYMENT_POINTS = 100f;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        game.playerLevel(1);
        JSONArray rows = new JSONArray().put(new JSONObject().put("id", CACHE).put("name", "Test Cache").put("icon", "graphics/icons/cargo/chip1.png")
                .put("rarity", "20").put("kind", SubroutineKind.MODSPEC_CACHE.id()).put("salvage_chance", "0.5"));
        TestItemRows.register(rows);
        ModspecCaches.register(rows);
    }

    private void registerCacheRate(String perHundredDeploymentPoints) throws Exception {
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray().put(new JSONObject().put("drop", ChartFleetLoot.MODSPEC_CACHE_RATE)
                .put("per_100_dp", perHundredDeploymentPoints).put("curve", "linear").put("difficulty_scaling", "0")));
        BattleLootRates.load();
    }

    private static ChartLootContext withLine(ChartModifier modifier, float value) {
        return new ChartLootContext(ChartGenContext.of(List.of(new ChartGenContext.AppliedEffect(modifier, value))), 5);
    }

    private static float cachesPerFleet(ChartLootContext loot) {
        return cachesPerFleet(loot, 1f);
    }

    private static float cachesPerFleet(ChartLootContext loot, float itemQuantityMult) {
        Random random = new Random(5L);
        int caches = 0;
        ChartFleetLoot.Battle battle = new ChartFleetLoot.Battle(LOOT_DEPLOYMENT_POINTS, 1f, List.of(), itemQuantityMult);
        for (int trial = 0; trial < TRIALS; trial++) {
            List<ItemData> items = ChartFleetLoot.modspecCaches(loot, LOOT_DEPLOYMENT_POINTS, battle, random).items();
            assertTrue(items.stream().allMatch(item -> CACHE.equals(item.definitionId())));
            caches += items.size();
        }
        return caches / (float) TRIALS;
    }

    @Test
    void chartFleetsDropCachesAtTheRateTimesEachCachesSalvageChanceAndTheHullItemAndSubroutineQuantity() throws Exception {
        registerCacheRate("0.4");

        assertEquals(0.4f * 0.5f, cachesPerFleet(ChartLootContext.atTier(5)), 0.01f);
        assertEquals(0.4f * 0.5f * 1.5f, cachesPerFleet(withLine(ChartModifier.CHART_ITEM_PERCENT, 50f)), 0.01f);
        assertEquals(0.4f * 0.5f * 1.5f, cachesPerFleet(withLine(ChartModifier.CHART_SUBROUTINE_PERCENT, 50f)), 0.01f);
        assertEquals(0.4f * 0.5f * 1.5f, cachesPerFleet(withLine(ChartModifier.CHART_QUANTITY_PERCENT, 50f)), 0.01f);
    }

    @Test
    void eliteShipsRaiseTheCachesTheirFleetDrops() throws Exception {
        registerCacheRate("0.4");

        assertEquals(0.4f * 0.5f * 2f, cachesPerFleet(ChartLootContext.atTier(5), 2f), 0.015f);
    }

    @Test
    void belowTheHullItemDropLevelChartFleetsDropNoCaches() throws Exception {
        registerCacheRate("0.4");
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, 5);
        HullItemDropSetting.reloadSettings();

        assertEquals(0f, cachesPerFleet(ChartLootContext.atTier(5)), 0f);
    }

    @Test
    void withoutTheCacheRateChartFleetsDropNoCaches() {
        assertSame(Loot.NONE, ChartFleetLoot.modspecCaches(ChartLootContext.atTier(5), LOOT_DEPLOYMENT_POINTS,
                new ChartFleetLoot.Battle(LOOT_DEPLOYMENT_POINTS, 1f, List.of(), 1f), new Random(1L)));
    }

    @Test
    void doctrineArchivesReadItemQuantityTheHullItemLineAndTheSubroutineLine() {
        ChartLootContext bossLoot = new ChartLootContext(ChartGenContext.of(List.of(
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_QUANTITY_PERCENT, 10f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, 20f),
                new ChartGenContext.AppliedEffect(ChartModifier.CHART_SUBROUTINE_PERCENT, 30f))), 5);

        assertEquals(1.6f, ChartFleetLoot.doctrineArchiveQuantity(bossLoot, 1f).mult(), 1e-5f);
        assertEquals(0.8f, ChartFleetLoot.doctrineArchiveQuantity(bossLoot, 0.5f).mult(), 1e-5f);
    }
}
