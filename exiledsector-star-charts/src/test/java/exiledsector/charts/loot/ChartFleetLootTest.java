package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.TestCsv;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.ItemData;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.loot.BattleLootRates;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import exiledsector.loot.Loot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartFleetLootTest {

    private static final String RUN_ID = "fleetLootRun";
    private static final String BOSS_ID = "boss";
    private static final String AUGMENTATION = Nanoswarm.AUGMENTATION.itemId();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        StarChartCipher.registerAll();
        sector = game.sector();
        game.intelManager();
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(10);
        when(sector.getPlayerStats()).thenReturn(playerStats);
    }

    private static JSONObject rule(String source, float chartsPerHundredFleetPoints, int tier) throws Exception {
        float chance = chartsPerHundredFleetPoints * ChartFleetLoot.expectedFleetPoints(tier, false) / 100f;
        return new JSONObject().put("source", source).put("chance", String.valueOf(chance));
    }

    private ChartRun storeLiveRun(int tier) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(tier, "hegemony", BOSS_ID, 4, 6));
        run.recordArrival();
        ChartRuns.store(run);
        return run;
    }

    private static Loot rollAlone(SectorAPI sector, CampaignFleetAPI fleet, float defeatedDeploymentPoints, Random random) {
        return ChartFleetLoot.roll(sector, fleet, defeatedDeploymentPoints, new ChartFleetLoot.Battle(defeatedDeploymentPoints, 1f, List.of(), 1f), random);
    }

    private static Loot rollAlone(SectorAPI sector, CampaignFleetAPI fleet, ChartRun run, ChartGenContext context,
                                                float defeatedDeploymentPoints, Random random) {
        return ChartFleetLoot.roll(sector, fleet, run, new ChartLootContext(context, run.tier()), defeatedDeploymentPoints,
                new ChartFleetLoot.Battle(defeatedDeploymentPoints, 1f, List.of(), 1f), random);
    }

    private static int chartCount(Loot loot) {
        return (int) loot.items().stream().filter(item -> item.toSpecialItem().getId().equals(ItemData.STAR_CHART_ITEM_ID)).count();
    }

    @Test
    void aFleetBeatenOverSeveralBattlesDropsItsLootOnceInTotal() {
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f);

        assertEquals(0.4f, ChartFleetLedger.claimShare(fleet, 40f), 1e-6f);
        assertEquals(0.6f, ChartFleetLedger.claimShare(fleet, 80f), 1e-6f);
        assertEquals(0f, ChartFleetLedger.claimShare(fleet, 20f));
    }

    @Test
    void aSplitFleetRollsItsLootInProportionToTheDeploymentPointsDestroyed() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_fleet", 2f, 7)));
        storeLiveRun(7);
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f);
        Random random = new Random(3L);

        Loot firstBattle = rollAlone(sector, fleet, 50f, random);
        Loot secondBattle = rollAlone(sector, fleet, 50f, random);
        Loot thirdBattle = rollAlone(sector, fleet, 50f, random);

        assertEquals(1, chartCount(firstBattle));
        assertEquals(7, ItemData.ofStarChart(firstBattle.items().get(0).toSpecialItem()).preview().tier());
        assertEquals(1, chartCount(secondBattle));
        assertTrue(thirdBattle.isEmpty());
    }

    @Test
    void onlyFleetsOfTheLiveRunRollAnything() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_fleet", 1f, 5)));
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f);

        assertTrue(rollAlone(sector, fleet, 100f, new Random(1L)).isEmpty(), "no run stored");
        storeLiveRun(5);
        assertTrue(rollAlone(sector, ChartFleetFixtures.chartFleet("other", "otherRun", 100f), 100f, new Random(1L)).isEmpty());
        assertTrue(rollAlone(sector, mock(CampaignFleetAPI.class), 100f, new Random(1L)).isEmpty());
        assertEquals(1, chartCount(rollAlone(sector, fleet, 100f, new Random(1L))));
    }

    private void registerCraftingRate(String per100DeploymentPoints) throws Exception {
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray().put(new JSONObject().put("drop", BattleLootRates.CRAFTING_ITEM_RATE).put("per_100_dp", per100DeploymentPoints)
                .put("curve", "linear").put("difficulty_scaling", "0")));
        BattleLootRates.load();
    }

    private void registerCraftingDrops(JSONObject... rows) throws Exception {
        JSONArray table = new JSONArray();
        for (JSONObject row : rows) {
            table.put(row);
        }
        TestCsv.serve(game.settings(), "item", CraftingDrops.DATA_PATH, table);
        CraftingDrops.load();
    }

    private static JSONObject craftingDrop(String itemId, String weight, String chartOnly) throws Exception {
        return new JSONObject().put("item", itemId).put("weight", weight).put("chart_only", chartOnly);
    }

    @Test
    void aChartFleetRollsCraftingItemsOnlyFromTheDeploymentPointsItStillOwesSoARebuiltFleetCannotBeFarmed() throws Exception {
        registerCraftingRate("2");
        registerCraftingDrops(craftingDrop(AUGMENTATION, "1", "FALSE"));
        ChartRun run = storeLiveRun(6);
        CampaignFleetAPI guard = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f);

        Loot halfKilled = rollAlone(sector, guard, run, ChartGenContext.none(), 50f, new Random(1L));
        Loot rebuiltAndKilled = rollAlone(sector, guard, run, ChartGenContext.none(), 100f, new Random(1L));
        Loot farmedAgain = rollAlone(sector, guard, run, ChartGenContext.none(), 100f, new Random(1L));

        assertEquals(Map.of(AUGMENTATION, 1), halfKilled.materials());
        assertEquals(Map.of(AUGMENTATION, 1), rebuiltAndKilled.materials());
        assertTrue(farmedAgain.isEmpty());
    }
}
