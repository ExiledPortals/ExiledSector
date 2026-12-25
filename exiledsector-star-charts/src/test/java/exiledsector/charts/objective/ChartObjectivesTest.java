package exiledsector.charts.objective;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.impl.campaign.CargoPodsEntityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.MutableValue;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.run.ChartContentListener;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.loot.TestChartDrops;
import exiledsector.items.ItemData;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.loot.Loot;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ChartObjectivesTest {

    private static final String RUN_ID = "objectiveRun";

    @RegisterExtension
    final TestGame game = new TestGame();

    private SectorAPI sector;
    private StarSystemAPI system;
    private MutableValue credits;
    private final List<CampaignFleetAPI> systemFleets = new ArrayList<>();
    private final FakeChartContentEngine tags = new FakeChartContentEngine();

    @BeforeEach
    void setUp() {
        sector = game.sector();
        system = mock(StarSystemAPI.class);
        when(sector.getStarSystem(ChartIds.systemId(RUN_ID))).thenReturn(system);
        when(system.getFleets()).thenAnswer(invocation -> new ArrayList<>(systemFleets));
        credits = mock(MutableValue.class);
        when(game.cargo().getCredits()).thenReturn(credits);
        game.intelManager();
    }

    private ChartRun openRun() {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(7, "hegemony", "boss", 4, 6));
        run.recordArrival();
        ChartRuns.store(run);
        return run;
    }

    private CampaignFleetAPI fleet(String id, boolean ofThisRun) {
        CampaignFleetAPI fleet = tags.tagged(mock(CampaignFleetAPI.class));
        when(fleet.getId()).thenReturn(id);
        if (ofThisRun) {
            fleet.addTag(ChartIds.runTag(RUN_ID));
        }
        return fleet;
    }

    @Test
    void onlyDestroyingTheBossCompletesTheChartOnceAndGrantsNoCredits() {
        ChartRun run = openRun();

        assertFalse(ChartObjectives.fleetGone(sector, fleet("guard", true), FleetDespawnReason.DESTROYED_BY_BATTLE, null));
        assertFalse(run.isObjectiveComplete());
        verify(credits, never()).add(anyFloat());

        assertTrue(ChartObjectives.fleetGone(sector, fleet("boss", true), FleetDespawnReason.NO_MEMBERS, null));
        assertTrue(run.isObjectiveComplete());

        assertFalse(ChartObjectives.fleetGone(sector, fleet("boss", true), FleetDespawnReason.DESTROYED_BY_BATTLE, null));
        verify(credits, never()).add(anyFloat());
    }

    @Test
    void despawnsThatAreNotDefeatsOrBelongToOtherRunsAreIgnored() {
        ChartRun run = openRun();

        assertFalse(ChartObjectives.fleetGone(sector, fleet("boss", true), FleetDespawnReason.PLAYER_FAR_AWAY, null));
        assertFalse(ChartObjectives.fleetGone(sector, fleet("boss", false), FleetDespawnReason.DESTROYED_BY_BATTLE, null));
        assertFalse(ChartObjectives.fleetGone(sector, fleet("patrol", true), FleetDespawnReason.DESTROYED_BY_BATTLE, null));
        assertFalse(run.isObjectiveComplete());
    }

    @Test
    void nothingCountsOnceTheRunIsClosing() {
        ChartRun run = openRun();
        run.beginClosing();

        assertFalse(ChartObjectives.fleetGone(sector, fleet("boss", true), FleetDespawnReason.DESTROYED_BY_BATTLE, null));
        assertFalse(run.isObjectiveComplete());
        verify(credits, never()).add(anyFloat());
    }

    @Test
    void theFleetListenerForwardsDefeatsAndSurvivesErrors() {
        ChartRun run = openRun();
        ChartContentListener listener = new ChartContentListener();
        CampaignFleetAPI broken = mock(CampaignFleetAPI.class);
        when(broken.hasTag(Mockito.anyString())).thenThrow(new IllegalStateException("odd fleet"));

        listener.reportFleetDespawnedToListener(broken, FleetDespawnReason.DESTROYED_BY_BATTLE, null);
        listener.reportFleetDespawnedToListener(fleet("boss", true), FleetDespawnReason.DESTROYED_BY_BATTLE, null);

        assertTrue(run.isObjectiveComplete());
    }

    @Test
    void reconcilingCatchesABossThatVanishedWithoutAnEvent() {
        ChartRun run = openRun();
        CampaignFleetAPI boss = fleet("boss", true);
        systemFleets.add(boss);
        systemFleets.add(fleet("guard", true));

        assertFalse(ChartObjectives.reconcile(sector));
        assertFalse(run.isObjectiveComplete());

        when(boss.isDespawning()).thenReturn(true);
        assertTrue(ChartObjectives.reconcile(sector));
        assertTrue(run.isObjectiveComplete());
        assertFalse(ChartObjectives.reconcile(sector));
    }

    private CampaignFleetAPI bossFleet(String... memberIds) {
        CampaignFleetAPI boss = fleet("boss", true);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        List<FleetMemberAPI> members = new ArrayList<>();
        for (String memberId : memberIds) {
            FleetMemberAPI member = mock(FleetMemberAPI.class);
            when(member.getId()).thenReturn(memberId);
            members.add(member);
        }
        when(fleetData.getMembersListCopy()).thenAnswer(invocation -> new ArrayList<>(members));
        when(boss.getFleetData()).thenReturn(fleetData);
        when(boss.getFlagship()).thenAnswer(invocation -> members.isEmpty() ? null : members.get(0));
        return boss;
    }

    private ChartRun openBossRun(String flagshipId) {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(7, "hegemony", "boss", ChartBossType.FLEET, 4, 6,
                List.of(), flagshipId));
        run.recordArrival();
        ChartRuns.store(run);
        return run;
    }

    @Test
    void losingTheFlagshipCompletesTheBossObjectiveWhileTheRestOfItsFleetLivesOn() {
        ChartRun run = openBossRun("flagship");
        systemFleets.add(bossFleet("flagship", "escort"));

        assertFalse(ChartObjectives.reconcile(sector));
        assertFalse(run.isObjectiveComplete());

        systemFleets.set(0, bossFleet("escort"));
        assertTrue(ChartObjectives.reconcile(sector));
        assertTrue(run.isObjectiveComplete());
    }

    @Test
    void aRunWithoutARecordedFlagshipAdoptsTheBossFleetsCurrentOne() {
        ChartRun run = openBossRun(null);
        systemFleets.add(bossFleet("flagship", "escort"));

        assertFalse(ChartObjectives.reconcile(sector));
        assertEquals("flagship", run.bossFlagshipId());

        systemFleets.set(0, bossFleet("escort"));
        assertTrue(ChartObjectives.reconcile(sector));
        assertTrue(run.isObjectiveComplete());
    }

    @Test
    void theBossFlagshipFallingInBattleCompletesTheObjectiveWithoutTouchingTheCargo() {
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        List<FleetMemberAPI> members = boss.getFleetData().getMembersListCopy();

        assertTrue(ChartObjectives.bossFellInBattle(sector, boss, List.of(members.get(1))).isEmpty());
        assertTrue(ChartObjectives.bossFellInBattle(sector, fleet("guard", true), List.of(members.get(0))).isEmpty());
        assertFalse(run.isObjectiveComplete());

        ChartObjectives.bossFellInBattle(sector, boss, members);

        assertTrue(run.isObjectiveComplete());
        verify(credits, never()).add(anyFloat());
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
        assertTrue(ChartObjectives.bossFellInBattle(sector, boss, members).isEmpty());
        assertFalse(ChartObjectives.reconcile(sector));
    }

    @Test
    void theBossFallingInBattleDropsItsGuaranteedStarChartOnceAtTheRunTierOrAbove() throws Exception {
        StarChartFixtures.registerShipped();
        TestChartDrops.use(game.settings(), new JSONArray().put(new JSONObject().put("source", "chart_boss").put("guaranteed", "1")
                .put("same_tier", "0").put("plus_1", "1")));
        openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        List<FleetMemberAPI> members = boss.getFleetData().getMembersListCopy();

        Loot loot = ChartObjectives.bossFellInBattle(sector, boss, members);

        List<ItemData> charts = loot.items().stream().filter(item -> item.toSpecialItem().getId().equals(ItemData.STAR_CHART_ITEM_ID)).toList();
        assertEquals(1, charts.size(), loot.toString());
        assertEquals(8, charts.get(0).preview().tier());
        assertTrue(ChartObjectives.bossFellInBattle(sector, boss, members).isEmpty());
    }

    @Test
    void aTwinnedBossDropsItsOwnGuaranteedStarChartOnceWhenItsFlagshipFallsEvenAfterTheObjectiveIsDone() throws Exception {
        StarChartFixtures.registerShipped();
        TestChartDrops.use(game.settings(), new JSONArray().put(new JSONObject().put("source", "chart_boss").put("guaranteed", "1")
                .put("same_tier", "0").put("plus_1", "1")));
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship");
        CampaignFleetAPI twin = fleet("twin", true);
        MemoryAPI twinMemory = FakeChartContentEngine.memory();
        when(twin.getMemoryWithoutUpdate()).thenReturn(twinMemory);
        twinMemory.set(ChartIds.fleetRunKey(RUN_ID), true);
        ChartFleetMarks.markTwinBoss(twin, "twinFlagship");
        FleetMemberAPI twinFlagship = mock(FleetMemberAPI.class);
        when(twinFlagship.getId()).thenReturn("twinFlagship");
        FleetMemberAPI twinEscort = mock(FleetMemberAPI.class);
        when(twinEscort.getId()).thenReturn("twinEscort");

        assertEquals(1, chartsIn(ChartObjectives.bossFellInBattle(sector, boss, boss.getFleetData().getMembersListCopy())));
        assertTrue(run.isObjectiveComplete());
        assertTrue(ChartObjectives.bossFellInBattle(sector, twin, List.of(twinEscort)).isEmpty());

        Loot twinLoot = ChartObjectives.bossFellInBattle(sector, twin, List.of(twinEscort, twinFlagship));

        assertEquals(1, chartsIn(twinLoot));
        assertEquals(8, twinLoot.items().get(0).preview().tier());
        assertTrue(ChartObjectives.bossFellInBattle(sector, twin, List.of(twinFlagship)).isEmpty());
    }

    private CargoAPI podCargo() {
        CargoAPI podCargo = mock(CargoAPI.class);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createCargo(true)).thenReturn(podCargo);
        game.global().when(Global::getFactory).thenReturn(factory);
        return podCargo;
    }

    private CustomCampaignEntityAPI podsLandIn(LocationAPI location) {
        CustomCampaignEntityAPI pods = tags.tagged(mock(CustomCampaignEntityAPI.class));
        when(pods.getLocation()).thenReturn(new Vector2f());
        when(pods.getVelocity()).thenReturn(new Vector2f());
        when(pods.getCargo()).thenReturn(mock(CargoAPI.class));
        when(pods.getContainingLocation()).thenReturn(location);
        when(location.addCustomEntity(any(), any(), eq(Entities.CARGO_PODS), any())).thenReturn(pods);
        return pods;
    }

    private void useGuaranteedBossChart() throws Exception {
        StarChartFixtures.registerShipped();
        TestChartDrops.use(game.settings(), new JSONArray().put(new JSONObject().put("source", "chart_boss").put("guaranteed", "1")
                .put("same_tier", "0").put("plus_1", "1")));
    }

    private static BattleLoot wonBattle() {
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));
        battle.setPlayerWon(true);
        return battle;
    }

    private static BattleEngagement engagementLosing(CampaignFleetAPI sourceFleet, List<FleetMemberAPI> lost) {
        return new BattleEngagement(member -> sourceFleet, 1f, 0f, lost);
    }

    private static int chartsAddedTo(CargoAPI cargo) {
        ArgumentCaptor<SpecialItemData> specials = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(cargo, Mockito.atLeast(0)).addSpecial(specials.capture(), anyFloat());
        return (int) specials.getAllValues().stream().filter(special -> ItemData.STAR_CHART_ITEM_ID.equals(special.getId())).count();
    }

    @Test
    void aBossFallingInAWonEngagementCountsOnlyOnceItsRewardsReachTheLootScreen() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        BattleLoot battle = wonBattle();

        BossDefeatLootSource.INSTANCE.recordEngagement(battle, engagementLosing(boss, boss.getFleetData().getMembersListCopy()));
        assertFalse(run.isObjectiveComplete());

        CargoAPI lootScreen = mock(CargoAPI.class);
        BossDefeatLootSource.INSTANCE.addEncounterLoot(battle, lootScreen);
        BossDefeatLootSource.INSTANCE.addEncounterLoot(battle, lootScreen);

        assertTrue(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(lootScreen));
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
    }

    @Test
    void aBossThatFellBeforeTheBattleWasLostIsLeftOpenUntilTheDialogClosesThenDropsItsRewardsAsPodsBesideItsFleet() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        BattleLoot battle = wonBattle();
        BossDefeatLootSource.INSTANCE.recordEngagement(battle, engagementLosing(boss, List.of(boss.getFleetData().getMembersListCopy().get(0))));
        battle.setPlayerWon(false);
        BossDefeatLootSource.INSTANCE.engagementLost(battle, engagementLosing(boss, List.of()));
        assertFalse(run.isObjectiveComplete());

        CampaignFleetAPI survivingEscort = bossFleet("escort");
        when(survivingEscort.getContainingLocation()).thenReturn(system);
        when(survivingEscort.getLocation()).thenReturn(new Vector2f(500f, -100f));
        systemFleets.add(survivingEscort);
        when(system.getId()).thenReturn(ChartIds.systemId(RUN_ID));
        CargoAPI podCargo = podCargo();
        CustomCampaignEntityAPI pods = podsLandIn(system);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(mock(InteractionDialogAPI.class));
        assertFalse(ChartObjectives.reconcile(sector));
        assertFalse(run.isObjectiveComplete());

        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(null);
        assertTrue(ChartObjectives.reconcile(sector));

        assertTrue(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(podCargo));
        verify(pods.getCargo()).addAll(podCargo);
        assertEquals(new Vector2f(500f, -100f), pods.getLocation());
        assertTrue(ChartIds.belongsToRun(pods, RUN_ID));
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
    }

    @Test
    void aBossThatFellInALostEngagementOfABattleThePlayerGoesOnToWinRewardsOnTheLootScreen() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));
        BossDefeatLootSource.INSTANCE.engagementLost(battle, engagementLosing(boss, List.of(boss.getFleetData().getMembersListCopy().get(0))));
        assertFalse(run.isObjectiveComplete());

        battle.setPlayerWon(true);
        BossDefeatLootSource.INSTANCE.recordEngagement(battle, engagementLosing(boss, List.of(boss.getFleetData().getMembersListCopy().get(1))));
        CargoAPI lootScreen = mock(CargoAPI.class);
        BossDefeatLootSource.INSTANCE.addEncounterLoot(battle, lootScreen);

        assertTrue(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(lootScreen));
    }

    @Test
    void aBossDestroyedWithNoLootScreenDropsItsRewardsAsPodsWhereItFellInsteadOfIntoTheCargo() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship");
        when(boss.getContainingLocation()).thenReturn(system);
        when(boss.getLocation()).thenReturn(new Vector2f(-20f, 80f));
        CargoAPI podCargo = podCargo();
        CustomCampaignEntityAPI pods = podsLandIn(system);

        assertTrue(ChartObjectives.fleetGone(sector, boss, FleetDespawnReason.DESTROYED_BY_BATTLE, null));

        assertTrue(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(podCargo));
        assertEquals(new Vector2f(-20f, 80f), pods.getLocation());
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
    }

    @Test
    void aTwinnedBossThatFellInALostBattleDropsItsChartsAsPodsOnceTheDialogCloses() throws Exception {
        useGuaranteedBossChart();
        openBossRun("flagship");
        CampaignFleetAPI twin = fleet("twin", true);
        MemoryAPI twinMemory = FakeChartContentEngine.memory();
        when(twin.getMemoryWithoutUpdate()).thenReturn(twinMemory);
        twinMemory.set(ChartIds.fleetRunKey(RUN_ID), true);
        ChartFleetMarks.markTwinBoss(twin, "twinFlagship");
        FleetMemberAPI twinFlagship = mock(FleetMemberAPI.class);
        when(twinFlagship.getId()).thenReturn("twinFlagship");
        BattleLoot lostBattle = wonBattle();

        BossDefeatLootSource.INSTANCE.recordEngagement(lostBattle, engagementLosing(twin, List.of(twinFlagship)));
        lostBattle.setPlayerWon(false);
        BossDefeatLootSource.INSTANCE.engagementLost(lostBattle, engagementLosing(twin, List.of()));

        assertFalse(twinMemory.getBoolean(ChartIds.TWIN_BOSS_CHARTS_GIVEN_MEMORY_KEY));

        FleetDataAPI twinEscorts = mock(FleetDataAPI.class);
        when(twinEscorts.getMembersListCopy()).thenReturn(List.of(mock(FleetMemberAPI.class)));
        when(twin.getFleetData()).thenReturn(twinEscorts);
        when(twin.getContainingLocation()).thenReturn(system);
        when(twin.getLocation()).thenReturn(new Vector2f(40f, 40f));
        systemFleets.add(twin);
        CargoAPI podCargo = podCargo();
        podsLandIn(system);
        ChartObjectives.reconcileTwinBosses(sector);
        ChartObjectives.reconcileTwinBosses(sector);

        assertEquals(1, chartsAddedTo(podCargo));
        assertTrue(twinMemory.getBoolean(ChartIds.TWIN_BOSS_CHARTS_GIVEN_MEMORY_KEY));
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
    }

    @Test
    void aBossThatFellBeforeThePlayersFleetWasWipedIsCreditedBeforeTheRunClosesWithItsRewardsBesideTheRespawnedFleet() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship", "escort");
        BattleLoot battle = wonBattle();
        BossDefeatLootSource.INSTANCE.recordEngagement(battle, engagementLosing(boss, List.of(boss.getFleetData().getMembersListCopy().get(0))));
        battle.setPlayerWon(false);
        BossDefeatLootSource.INSTANCE.engagementLost(battle, engagementLosing(boss, List.of()));
        CampaignFleetAPI survivingEscort = bossFleet("escort");
        systemFleets.add(survivingEscort);
        LocationAPI respawnSystem = mock(LocationAPI.class);
        CampaignFleetAPI respawnedFleet = game.playerFleet();
        when(respawnedFleet.getContainingLocation()).thenReturn(respawnSystem);
        when(respawnedFleet.getLocation()).thenReturn(new Vector2f(300f, 200f));
        CargoAPI podCargo = podCargo();
        CustomCampaignEntityAPI pods = podsLandIn(respawnSystem);
        CargoPodsEntityPlugin podsPlugin = mock(CargoPodsEntityPlugin.class);
        when(pods.getCustomPlugin()).thenReturn(podsPlugin);
        run.recordLeftSystem();
        assertFalse(ChartObjectives.reconcile(sector));

        assertTrue(ChartObjectives.reconcileBeforeClosing(sector, run));

        assertTrue(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(podCargo));
        assertEquals(new Vector2f(300f, 200f), pods.getLocation());
        assertFalse(ChartIds.belongsToRun(pods, RUN_ID));
        verify(podsPlugin).setNeverExpire(true);
        verify(game.cargo(), never()).addSpecial(Mockito.any(), anyFloat());
        assertFalse(ChartObjectives.reconcileBeforeClosing(sector, run));
        assertEquals(1, chartsAddedTo(podCargo));
    }

    @Test
    void aTwinnedBossWhoseFlagshipFellBeforeThePlayersFleetWasWipedDropsItsChartsOnceBesideTheRespawnedFleet() throws Exception {
        useGuaranteedBossChart();
        ChartRun run = openBossRun("flagship");
        systemFleets.add(bossFleet("flagship", "escort"));
        CampaignFleetAPI twin = fleet("twin", true);
        MemoryAPI twinMemory = FakeChartContentEngine.memory();
        when(twin.getMemoryWithoutUpdate()).thenReturn(twinMemory);
        ChartFleetMarks.markTwinBoss(twin, "twinFlagship");
        FleetDataAPI twinEscorts = mock(FleetDataAPI.class);
        when(twinEscorts.getMembersListCopy()).thenReturn(List.of(mock(FleetMemberAPI.class)));
        when(twin.getFleetData()).thenReturn(twinEscorts);
        systemFleets.add(twin);
        LocationAPI respawnSystem = mock(LocationAPI.class);
        CampaignFleetAPI respawnedFleet = game.playerFleet();
        when(respawnedFleet.getContainingLocation()).thenReturn(respawnSystem);
        when(respawnedFleet.getLocation()).thenReturn(new Vector2f(300f, 200f));
        CargoAPI podCargo = podCargo();
        CustomCampaignEntityAPI pods = podsLandIn(respawnSystem);
        CargoPodsEntityPlugin podsPlugin = mock(CargoPodsEntityPlugin.class);
        when(pods.getCustomPlugin()).thenReturn(podsPlugin);
        run.recordLeftSystem();

        assertFalse(ChartObjectives.reconcileBeforeClosing(sector, run));
        ChartObjectives.reconcileBeforeClosing(sector, run);

        assertFalse(run.isObjectiveComplete());
        assertEquals(1, chartsAddedTo(podCargo));
        assertTrue(twinMemory.getBoolean(ChartIds.TWIN_BOSS_CHARTS_GIVEN_MEMORY_KEY));
        verify(podsPlugin).setNeverExpire(true);
    }

    @Test
    void aClosingRunIsNotCreditedWhileItsBossStillFliesOrOnceItsFleetsAreGone() {
        ChartRun run = openBossRun("flagship");
        systemFleets.add(bossFleet("flagship", "escort"));
        run.beginClosing();

        assertFalse(ChartObjectives.reconcileBeforeClosing(sector, run));
        systemFleets.clear();
        assertFalse(ChartObjectives.reconcileBeforeClosing(sector, run));

        assertFalse(run.isObjectiveComplete());
    }
    private static int chartsIn(Loot loot) {
        return (int) loot.items().stream().filter(item -> item.toSpecialItem().getId().equals(ItemData.STAR_CHART_ITEM_ID)).count();
    }

    @Test
    void theFlagshipOnlyCountsForTheBossFleet() {
        ChartRun run = openBossRun("flagship");
        CampaignFleetAPI boss = bossFleet("flagship");
        CampaignFleetAPI guard = fleet("guard", true);
        systemFleets.addAll(List.of(boss, guard));

        assertFalse(ChartObjectives.reconcile(sector));
        assertFalse(run.isObjectiveComplete());
    }

    @Test
    void theIntelFollowsItsRunAndAsksToBeRemovedOnceTheRunIsGone() {
        ChartRun run = openRun();
        ChartObjectiveIntel intel = new ChartObjectiveIntel(RUN_ID);

        assertTrue(intel.belongsToRun(RUN_ID));
        assertFalse(intel.belongsToRun("other"));
        assertFalse(intel.belongsToRun(null));
        assertFalse(intel.shouldRemoveIntel());
        assertNull(intel.getMapLocation(null));
        assertNull(ChartObjectiveIntel.progressText(run));

        ChartRuns.delete(RUN_ID);
        assertTrue(intel.shouldRemoveIntel());
    }
}
