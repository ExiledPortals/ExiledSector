package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.ItemData;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartDropsTest {

    private static final String RUN_ID = "dropRun";
    private static final Set<String> CHART_CRAFTING_ITEM_IDS = Set.of(StarChartCipher.REFORGE.itemId(), StarChartCipher.ERASURE.itemId(),
            StarChartCipher.CARTOGRAPHY.itemId());
    private static final float BATTLE_CHANCE = 0.2f;
    private static final float BATTLE_DP_PER_TIER = 200f;
    private static final int BATTLE_MAX_TIER = 6;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        StarChartCipher.registerAll();
        TestCsv.serve(game.settings(), "item", CraftingDrops.DATA_PATH, ProjectFiles.csvRows(CraftingDrops.DATA_PATH));
        CraftingDrops.load();
        sector = game.sector();
        game.intelManager();
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(10);
        when(sector.getPlayerStats()).thenReturn(playerStats);
    }

    private static JSONObject rule(String source, float chance, float extraChance, float tierUpChance, float cipherChance) throws Exception {
        return new JSONObject().put("source", source).put("chance", String.valueOf(chance)).put("extra_chance", String.valueOf(extraChance))
                .put("same_tier", String.valueOf(1f - tierUpChance)).put("plus_1", String.valueOf(tierUpChance))
                .put("cipher_chance", String.valueOf(cipherChance));
    }

    private static JSONObject battleRule() throws Exception {
        return rule("battle", BATTLE_CHANCE, 0f, 0f, 0f).put("defeated_dp_per_tier", String.valueOf(BATTLE_DP_PER_TIER))
                .put("max_tier", String.valueOf(BATTLE_MAX_TIER));
    }

    private static int tierOf(ItemData chart) {
        return chart.preview().tier();
    }

    @Test
    void theShippedTableCoversEverySourceAndKeepsChartCraftingItemsInsideSystems() throws Exception {
        TestChartDrops.use(game.settings(), ChartTables.csvRows(ChartDropRules.PATH));

        for (ChartDrops.Source source : ChartDrops.Source.values()) {
            ChartDropRules.Rule rule = ChartDropRules.rule(source);
            assertNotNull(rule, source.name());
            assertTrue(rule.chance() > 0f, source.name());
            assertTrue(source.insideSystem() || rule.cipherChance() == 0f, source.name());
            assertTrue(source.insideSystem() || rule.catalystChance() == 0f, source.name());
            if (!source.insideSystem()) {
                assertTrue(rule.maxTier() <= 6, source.name() + " must leave the high tiers to the sustain loop");
                assertEquals(ChartDropRules.SAME_TIER_ONLY, rule.tierWeights(), source.name());
            }
        }
        for (ChartDrops.Source source : List.of(ChartDrops.Source.SYSTEM_SALVAGE, ChartDrops.Source.CHART_FLEET, ChartDrops.Source.CHART_BOSS)) {
            assertTrue(ChartDropRules.rule(source).catalystChance() > 0f, source.name());
        }
        ChartDropRules.Rule boss = ChartDropRules.rule(ChartDrops.Source.CHART_BOSS);
        assertTrue(boss.guaranteed() > 0);
        assertEquals(List.of(0f, 0f), boss.tierWeights().subList(0, 2), "boss charts drop at or above the run's tier");
        for (ChartDrops.Source source : ChartDrops.Source.values()) {
            if (source != ChartDrops.Source.CHART_BOSS) {
                assertEquals(0, ChartDropRules.rule(source).guaranteed(), source.name() + " guarantees nothing");
            }
        }
        assertEquals(0f, ChartDropRules.rule(ChartDrops.Source.CHART_FLEET).cipherChance(), "chart fleets drop crafting items per deployment point");
    }

    @Test
    void theBossGuaranteesItsChartsAtTheRunTierOrAboveWhateverItsChance() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_boss", 0f, 0f, 0.4f, 0f).put("guaranteed", "1")));
        Random random = new Random(11L);
        int trials = 3000;
        int tierUps = 0;
        for (int roll = 0; roll < trials; roll++) {
            List<ItemData> charts = ChartDrops.guaranteedCharts(ChartDrops.Source.CHART_BOSS, ChartLootContext.atTier(5), random);
            assertEquals(1, charts.size());
            int tier = tierOf(charts.get(0));
            assertTrue(tier == 5 || tier == 6, "tier " + tier);
            tierUps += tier == 6 ? 1 : 0;
        }
        assertEquals(0.4, tierUps / (double) trials, 0.03);
        for (int roll = 0; roll < 50; roll++) {
            assertEquals(15, tierOf(ChartDrops.guaranteedCharts(ChartDrops.Source.CHART_BOSS, ChartLootContext.atTier(15), random).get(0)));
        }
        assertTrue(ChartDrops.guaranteedCharts(ChartDrops.Source.CHART_FLEET, ChartLootContext.atTier(5), random).isEmpty());
        assertTrue(ChartDrops.guaranteedCharts(ChartDrops.Source.CHART_BOSS, ChartLootContext.of(null), random).isEmpty());
    }

    @Test
    void aWonBattleDropsTheTierItsStrongestDefeatedNpcLevelReached() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(battleRule()));
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));
        int seventhTierLevel = ChartTiers.forTier(7).levelMin();

        assertEquals(ChartDrops.NO_TIER, ChartDrops.battleTier(0f, 40));
        assertEquals(1, ChartDrops.battleTier(400f, 0));
        assertEquals(1, ChartDrops.battleTier(400f, ChartTiers.forTier(2).levelMin() - 1));
        assertEquals(2, ChartDrops.battleTier(400f, ChartTiers.forTier(2).levelMin()));
        assertEquals(7, ChartDrops.battleTier(400f, seventhTierLevel));
        assertEquals(BATTLE_MAX_TIER, tierOf(ChartDrops.roll(ChartDrops.Source.BATTLE, ChartDrops.battleTier(400f, seventhTierLevel), 100f,
                new Random(1L)).charts().get(0)));
    }

    private StarSystemAPI system(String runId) {
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(system.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(true);
        when(system.getTags()).thenReturn(List.of(ChartIds.SYSTEM_TAG, ChartIds.runTag(runId)));
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(runId));
        return system;
    }

    private ChartRun storeRun(int tier) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(tier, "hegemony", "boss", 4, 6));
        run.recordArrival();
        ChartRuns.store(run);
        return run;
    }

    @Test
    void systemSalvageDropsAtTheRunTierOnlyWhileTheRunIsLiveAndBattlesInsideLeaveItToTheFleetRolls() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("system_salvage", 1f, 0f, 0f, 10f)).put(rule("chart_fleet", 1f, 0f, 0f, 0f))
                .put(rule("salvage", 1f, 0f, 0f, 0f)).put(rule("battle", 1f, 0f, 0f, 0f)));
        StarSystemAPI system = system(RUN_ID);

        assertTrue(ChartDrops.forSalvage(sector, system, new Random(1L)).isEmpty(), "a system without a live run drops nothing");

        storeRun(9);
        ChartDrops.Rolled salvage = ChartDrops.forSalvage(sector, system, new Random(1L));
        assertEquals(9, tierOf(salvage.charts().get(0)));
        assertEquals(CHART_CRAFTING_ITEM_IDS, salvage.ciphers().keySet());
        assertTrue(ChartDrops.forBattle(system, 400f, 30, new Random(1L)).isEmpty());
        assertTrue(ChartDrops.forSalvage(sector, system("otherRun"), new Random(1L)).isEmpty());

        LocationAPI outside = mock(LocationAPI.class);
        assertEquals(1, tierOf(ChartDrops.forSalvage(sector, outside, new Random(1L)).charts().get(0)));
        assertTrue(ChartDrops.forSalvage(sector, outside, new Random(1L)).ciphers().isEmpty());
    }
}
