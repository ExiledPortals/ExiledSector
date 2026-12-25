package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec;
import exiledsector.TestCsv;
import exiledsector.charts.anomaly.stormfront.StormFront;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.content.ChartContentPlanner;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.DenseNebula;
import exiledsector.charts.anomaly.settlingdust.SettlingDust;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.ItemData;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.crafting.material.StarChartCipher;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import exiledsector.loot.FleetLootRules;
import exiledsector.loot.Loot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartFleetLootTest {

    private static final String RUN_ID = "fleetLootRun";
    private static final String BOSS_ID = "boss";
    private static final String AUGMENTATION = Nanoswarm.AUGMENTATION.itemId();
    private static final String CORRUPTION = Nanoswarm.CORRUPTION.itemId();
    private static final String REFORGE_CIPHER = StarChartCipher.REFORGE.itemId();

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
    void spawningRecordsTheFleetsStartingDeploymentPoints() {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MemoryAPI fleetMemory = FakeChartContentEngine.memory();
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI frigate = TestMember.member().deploymentPoints(10f).build();
        FleetMemberAPI cruiser = TestMember.member().deploymentPoints(15f).build();
        when(fleetData.getMembersListCopy()).thenReturn(List.of(frigate, cruiser));
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(fleet.getFleetPoints()).thenReturn(30);

        ChartFleetLedger.recordStart(fleet);

        assertEquals(25f, fleetMemory.getFloat(ChartIds.START_DP_MEMORY_KEY));
        assertEquals(30f, fleetMemory.getFloat(ChartIds.START_FP_MEMORY_KEY));
        assertTrue(ChartFleetLedger.hasLootLedger(fleet));
        assertFalse(ChartFleetLedger.hasLootLedger(mock(CampaignFleetAPI.class)));
    }

    @Test
    void aFleetBeatenOverSeveralBattlesDropsItsLootOnceInTotal() {
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f);

        assertEquals(0.4f, ChartFleetLedger.claimShare(fleet, 40f), 1e-6f);
        assertEquals(0.6f, ChartFleetLedger.claimShare(fleet, 80f), 1e-6f);
        assertEquals(0f, ChartFleetLedger.claimShare(fleet, 20f));
    }

    @Test
    void aFleetWhoseLootIsSpentPaysNoExiledSectorBattleLoot() {
        storeLiveRun(7);
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("convoy", RUN_ID, 100f);

        ChartFleetLedger.spendLoot(fleet);

        assertTrue(ChartFleetLedger.lootSpent(fleet));
        assertSame(FleetLootRules.SPENT, StarChartLootSource.INSTANCE.fleetLootRules(fleet));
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
    void aBattleInTheStormFrontDropsMoreItems() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_fleet", 2f, 7)));
        storeLiveRun(7);

        Loot calm = ChartFleetLoot.roll(sector, ChartFleetFixtures.chartFleet("calm", RUN_ID, 100f), 100f,
                new ChartFleetLoot.Battle(100f, 1f, List.of(), 1f), new Random(3L));
        Loot stormy = ChartFleetLoot.roll(sector, ChartFleetFixtures.chartFleet("stormy", RUN_ID, 100f), 100f,
                new ChartFleetLoot.Battle(100f, 1f, List.of(StormFront.INSTANCE), 1f), new Random(3L));

        assertTrue(chartCount(stormy) > chartCount(calm), chartCount(calm) + " -> " + chartCount(stormy));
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

    private static StarSystemAPI chartSystem(SectorEntityToken... runEntities) {
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(system.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(true);
        when(system.getTags()).thenReturn(List.of(ChartIds.SYSTEM_TAG, ChartIds.runTag(RUN_ID)));
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(RUN_ID));
        when(system.getEntitiesWithTag(ChartIds.CONTENT_TAG)).thenReturn(List.of(runEntities));
        return system;
    }

    private static SectorEntityToken siteDefendedBy(CampaignFleetAPI defenders) {
        SectorEntityToken site = mock(SectorEntityToken.class);
        when(site.hasTag(ChartIds.runTag(RUN_ID))).thenReturn(true);
        MemoryAPI siteMemory = FakeChartContentEngine.memory();
        siteMemory.set(ChartIds.VANILLA_DEFENDER_FLEET_MEMORY_KEY, defenders);
        when(site.getMemoryWithoutUpdate()).thenReturn(siteMemory);
        return site;
    }

    private static CampaignFleetAPI defenders(float deploymentPoints) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getId()).thenReturn("defenders");
        MemoryAPI fleetMemory = FakeChartContentEngine.memory();
        when(fleet.getMemoryWithoutUpdate()).thenReturn(fleetMemory);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI drone = TestMember.member().deploymentPoints(deploymentPoints).build();
        when(fleetData.getMembersListCopy()).thenReturn(List.of(drone));
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(fleet.getFleetPoints()).thenReturn(200);
        return fleet;
    }

    @Test
    void aSitesSpawnedDefendersBecomeAChartFleetWithTheirLedgerOnTheSite() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_fleet", 1f, 9)));
        TestChartLoot.use(game.settings(), new JSONArray().put(new JSONObject().put("id", "fleet_weapons1").put("drop_type", "weapon").put("scope", "fleet")
                .put("group", "weapons1").put("mode", "random").put("amount", "1")));
        storeLiveRun(9);
        CampaignFleetAPI drones = defenders(40f);
        SectorEntityToken probe = siteDefendedBy(drones);
        StarSystemAPI system = chartSystem(probe);

        assertTrue(ChartFleetLedger.adoptDefender(drones, system));
        assertTrue(ChartFleetLedger.hasLootLedger(drones));
        assertEquals(40f, probe.getMemoryWithoutUpdate().getFloat(ChartIds.START_DP_MEMORY_KEY));
        assertEquals(200f, probe.getMemoryWithoutUpdate().getFloat(ChartIds.START_FP_MEMORY_KEY));
        Mockito.verify(drones).addDropRandom(Mockito.<SalvageEntityGenDataSpec.DropData>argThat(drop -> "weapons1".equals(drop.group)));
        assertEquals(1, chartCount(rollAlone(sector, drones, 20f, new Random(3L))));

        MemoryAPI wipedByVanilla = FakeChartContentEngine.memory();
        when(drones.getMemoryWithoutUpdate()).thenReturn(wipedByVanilla);
        assertTrue(ChartFleetLedger.adoptDefender(drones, system));
        Mockito.verify(drones, Mockito.times(1)).addDropRandom(Mockito.any(SalvageEntityGenDataSpec.DropData.class));
        assertEquals(1, chartCount(rollAlone(sector, drones, 40f, new Random(3L))), "a rematch drops only the half not yet dropped");
        assertTrue(rollAlone(sector, drones, 40f, new Random(3L)).isEmpty());
    }

    @Test
    void fleetsThatDefendNoSiteOfTheLiveRunAreNotAdopted() {
        storeLiveRun(9);
        CampaignFleetAPI stray = defenders(40f);
        StarSystemAPI system = chartSystem(siteDefendedBy(defenders(10f)));

        assertFalse(ChartFleetLedger.adoptDefender(stray, system));
        assertFalse(ChartFleetLedger.adoptDefender(defenders(40f), mock(LocationAPI.class)));
        assertFalse(ChartFleetLedger.hasLootLedger(stray));
    }

    @Test
    void aTwinnedBossCountsTheBossFleetPointsTwiceInWhatTheTierSpawns() {
        ChartTier base = ChartTiers.forTier(10);
        float bossFleetPoints = ChartTier.fleetPoints(Math.min(ChartContentPlanner.BOSS_SIZE_CAP, base.bossSize()));

        assertTrue(base.boss());
        assertEquals(bossFleetPoints, ChartFleetLoot.expectedFleetPoints(10, true) - ChartFleetLoot.expectedFleetPoints(10, false), 0.01f);
    }

    private ChartRun liveTierSixRun() {
        return storeLiveRun(6);
    }

    private ChartRun tierSixRunFullOfSettlingDust() {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(6, "hegemony", BOSS_ID, 4, 6, List.of(DenseNebula.ANOMALY_ID)));
        run.recordArrival();
        ChartRuns.store(run);
        for (int battle = 0; battle < SettlingDust.BASE_MAX_STACKS; battle++) {
            SettlingDust.battleWon(new AnomalyRun(run, null));
        }
        return run;
    }

    private static CampaignFleetAPI bossFleet() {
        return ChartFleetFixtures.chartFleet(BOSS_ID, RUN_ID, 200f);
    }

    private static CampaignFleetAPI twinBossFleet() {
        CampaignFleetAPI twin = ChartFleetFixtures.chartFleet("twin", RUN_ID, 200f);
        ChartFleetMarks.markTwinBoss(twin, "twinFlagship");
        return twin;
    }

    private static ChartGenContext with(ChartModifier effect, float value) {
        return ChartGenContext.of(List.of(new AppliedEffect(effect, value)));
    }

    static Stream<Arguments> bossOnlyStarChartBonuses() {
        Function<ChartFleetLootTest, ChartRun> liveRun = ChartFleetLootTest::liveTierSixRun;
        Supplier<CampaignFleetAPI> boss = ChartFleetLootTest::bossFleet;
        return Stream.of(
                Arguments.of("no bonus", liveRun, ChartGenContext.none(), boss, 0f),
                Arguments.of("the hoard", liveRun, with(ChartModifier.CHART_BOSS_SPOILS_PERCENT, 100f), boss, 100f),
                Arguments.of("the boss star chart line", liveRun, with(ChartModifier.CHART_BOSS_STAR_CHART_PERCENT, 100f), boss, 100f),
                Arguments.of("a twinned boss with the boss star chart line", liveRun, with(ChartModifier.CHART_BOSS_STAR_CHART_PERCENT, 100f),
                        (Supplier<CampaignFleetAPI>) ChartFleetLootTest::twinBossFleet, 100f),
                Arguments.of("settling dust at its full stacks", (Function<ChartFleetLootTest, ChartRun>) ChartFleetLootTest::tierSixRunFullOfSettlingDust,
                        ChartGenContext.none(), boss, SettlingDust.BASE_MAX_STACKS * SettlingDust.STAR_CHART_PERCENT_PER_STACK));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bossOnlyStarChartBonuses")
    void theBossRollsItsOwnShareAndBossStarChartBonusesScaleOnlyIt(String label, Function<ChartFleetLootTest, ChartRun> runSetup, ChartGenContext context,
                                                                     Supplier<CampaignFleetAPI> boss, float bossStarChartPercent) throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(rule("chart_fleet", 1f, 6)).put(rule("chart_boss", 1f, 6)));
        ChartRun run = runSetup.apply(this);
        int guardCharts = 1;
        int plainBossCharts = 2;

        Loot guardLoot = rollAlone(sector, ChartFleetFixtures.chartFleet("guard", RUN_ID, 100f), run, context, 100f, new Random(1L));
        Loot bossLoot = rollAlone(sector, boss.get(), run, context, 200f, new Random(1L));

        assertEquals(guardCharts, chartCount(guardLoot));
        assertEquals(Math.round(plainBossCharts * (1f + bossStarChartPercent / 100f)), chartCount(bossLoot));
    }

    @Test
    void aTwinnedBossCountsAsABoss() {
        ChartRun run = liveTierSixRun();

        assertTrue(ChartFleetLedger.isBoss(twinBossFleet(), run));
        assertFalse(ChartFleetLedger.isBoss(ChartFleetFixtures.chartFleet("guard", RUN_ID, 200f), run));
    }

    @Test
    void aWholeTiersWorthOfFleetPointsDropsTheRowsChanceAndBiggerFleetsDropMore() throws Exception {
        TestChartDrops.use(game.settings(), new JSONArray().put(new JSONObject().put("source", "chart_fleet").put("chance", "1.5")));
        ChartRun run = storeLiveRun(10);
        float wholeChart = ChartFleetLoot.expectedFleetPoints(10, false);
        int charts = 0;
        int doubledCharts = 0;
        Random random = new Random(7L);
        for (int trial = 0; trial < 2000; trial++) {
            charts += chartCount(rollAlone(sector, ChartFleetFixtures.chartFleet("guard", RUN_ID, wholeChart), run,
                    ChartGenContext.none(), wholeChart, random));
            doubledCharts += chartCount(rollAlone(sector, ChartFleetFixtures.chartFleet("big", RUN_ID, 2f * wholeChart), run,
                    ChartGenContext.none(), 2f * wholeChart, random));
        }

        assertEquals(1.5, charts / 2000.0, 0.05);
        assertEquals(3.0, doubledCharts / 2000.0, 0.08);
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

    private static int total(Map<String, Integer> drops) {
        return drops.values().stream().mapToInt(Integer::intValue).sum();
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

    @Test
    void aChartFleetDropsTheRatePerDeploymentPointWhateverTheBattleAndCanDropChartOnlyItems() throws Exception {
        registerCraftingRate("1");
        registerCraftingDrops(craftingDrop(AUGMENTATION, "1", "FALSE"), craftingDrop(REFORGE_CIPHER, "1", "TRUE"));
        ChartRun run = storeLiveRun(8);
        ChartFleetLoot.Battle hardBattle = new ChartFleetLoot.Battle(200000f, 3f, List.of(), 1f);

        Map<String, Integer> drops = ChartFleetLoot.roll(sector, ChartFleetFixtures.chartFleet("guard", RUN_ID, 100000f), run,
                new ChartLootContext(ChartGenContext.none(), run.tier()), 100000f, hardBattle, new Random(1L)).materials();

        assertEquals(1000, total(drops));
        assertTrue(drops.getOrDefault(REFORGE_CIPHER, 0) > 400, drops.toString());
    }

    @Test
    void theChartTiersCraftingRarityTimesItemRarityMovesChartFleetDropsTowardRarerItems() throws Exception {
        registerCraftingRate("1");
        registerCraftingDrops(craftingDrop(AUGMENTATION, "3", "FALSE"), craftingDrop(CORRUPTION, "1", "FALSE"));
        ChartTiers.register(new JSONArray().put(new JSONObject().put("tier", "8").put("crafting_rarity", "1.5")));
        double exponent = Math.pow(3, -CraftingDrops.RARITY_FLATTENING);
        double corruptionShare = Math.pow(0.25, exponent) / (Math.pow(0.25, exponent) + Math.pow(0.75, exponent));
        ChartRun run = storeLiveRun(8);
        ChartGenContext treasure = ChartGenContext.of(List.of(new AppliedEffect(ChartModifier.CHART_ITEM_RARITY_PERCENT, 100f)));

        Map<String, Integer> drops = rollAlone(sector, ChartFleetFixtures.chartFleet("guard", RUN_ID, 100000f), run, treasure,
                100000f, new Random(1L)).materials();

        assertEquals(3f, new ChartLootContext(treasure, 8).multipliers(1f).craftingRarity(DropType.BASIC_CRAFTING_ITEM), 1e-6f);
        assertEquals(1000, total(drops));
        assertEquals(corruptionShare, drops.get(CORRUPTION) / 1000.0, 0.04);
    }

    @Test
    void theBossAddsNoCraftingItemsOfItsOwnBeyondItsDeploymentPoints() throws Exception {
        ChartRun run = storeLiveRun(6);

        Loot bossLoot = rollAlone(sector, ChartFleetFixtures.chartFleet(BOSS_ID, RUN_ID, 200f), run,
                ChartGenContext.none(), 200f, new Random(1L));

        assertTrue(bossLoot.materials().isEmpty(), bossLoot.toString());
    }

    @Test
    void aChartFleetGetsItsRunsItemChancesAndAnyOtherFleetTheGlobalOnes() throws Exception {
        ChartRun run = storeLiveRun(6);
        CampaignFleetAPI guard = ChartFleetFixtures.chartFleet("guard", RUN_ID, 80f);

        assertEquals(ChartGenContext.none().itemChances(), ChartLootContext.forFleet(mock(CampaignFleetAPI.class)).itemChances());
        assertEquals(ChartGenContext.none().itemChances(), ChartLootContext.forFleet(null).itemChances());
        assertEquals(ChartRunEffects.contextOf(run).itemChances(), ChartLootContext.forFleet(guard).itemChances());
        assertTrue(ChartFleetLedger.liveRunOf(guard) != null);
    }
}
