package exiledsector.items.drop;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import org.lwjgl.util.vector.Vector2f;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import data.scripts.campaign.plugins.amemory.SotfAMemoryFEContext;
import exiledsector.TestCsv;
import exiledsector.effectsource.PlayerEngagement;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.loot.TestChartDrops;
import exiledsector.charts.loot.ChartFleetFixtures;
import exiledsector.charts.loot.ChartFleetLoot;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.starchart.StarChartFixtures;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.loot.BattleLootRates;
import exiledsector.fleet.FleetFactions;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.testkit.RecordedKitMocks;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ItemLootListenerTest {

    private static final String TAG = "exiledSector_npcTree|generated|1|root,socket_1|sockets:socket_1=npc:volume_subroutine/12";
    private static final String TEST_DROPS = "test_drops";
    private static final String SECTION_ITEM_TAG = TAG + "|frameworkTypes:bridge+reactor|frameworkSockets:bridge=npc:bridge_basic/3";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private CargoAPI playerCargo;
    private CargoAPI battleCargo;
    private LocationAPI battleSystem;
    private CustomCampaignEntityAPI pods;
    private final ItemLootListener listener = new ItemLootListener();

    @BeforeEach
    void setUp() throws Exception {
        playerCargo = game.cargo();
        battleCargo = mock(CargoAPI.class);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createCargo(true)).thenReturn(battleCargo);
        game.global().when(Global::getFactory).thenReturn(factory);
        battleSystem = mock(LocationAPI.class);
        pods = mock(CustomCampaignEntityAPI.class);
        when(pods.getLocation()).thenReturn(new Vector2f());
        when(pods.getVelocity()).thenReturn(new Vector2f());
        when(pods.getCargo()).thenReturn(mock(CargoAPI.class));
        when(battleSystem.addCustomEntity(any(), any(), Mockito.eq(Entities.CARGO_PODS), any())).thenReturn(pods);
        when(game.playerFleet().getContainingLocation()).thenReturn(battleSystem);
        when(game.playerFleet().getLocation()).thenReturn(new Vector2f(10f, 20f));
        game.playerFleetData();
        game.playerLevel(1);
        SkillType rootType = new SkillType.Builder("root_type", "root", "a.png", SkillTier.ROOT).build();
        SkillType socketType = new SkillType.Builder("socket", "socket", "a.png", SkillTier.SOCKET).build();
        SkillTree.registerType(rootType);
        SkillTree.registerType(socketType);
        SkillTree.register(new SkillNode("root", rootType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("socket_1", socketType, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "volume_subroutine").put("kind", "MODSPEC_CACHE").put("rarity", "10")));
        FactionFleetDrops.register(TEST_DROPS, Map.of("volume_subroutine", FactionFleetDrops.Source.anyFaction(1f)));
    }

    private static FleetMemberAPI flagship(String id) {
        return flagship(id, TAG);
    }

    private static FleetMemberAPI flagship(String id, String tag) {
        return TestMember.member(id).variant(TestVariant.variant().tags(tag).build()).build();
    }

    private static EngagementResultAPI engagement(BattleAPI battle, List<FleetMemberAPI> destroyed, List<FleetMemberAPI> disabled) {
        FleetMemberAPI playerShip = flagship("player_ship");
        EngagementResultForFleetAPI player = mock(EngagementResultForFleetAPI.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.getDestroyed()).thenReturn(List.of(playerShip));
        EngagementResultForFleetAPI enemy = mock(EngagementResultForFleetAPI.class);
        when(enemy.getDestroyed()).thenReturn(destroyed);
        when(enemy.getDisabled()).thenReturn(disabled);
        EngagementResultAPI result = mock(EngagementResultAPI.class);
        when(result.getBattle()).thenReturn(battle);
        when(result.didPlayerWin()).thenReturn(true);
        when(result.getWinnerResult()).thenReturn(player);
        when(result.getLoserResult()).thenReturn(enemy);
        return result;
    }

    private static FleetEncounterContextPlugin context(BattleAPI battle) {
        FleetEncounterContextPlugin context = mock(FleetEncounterContextPlugin.class);
        when(context.getBattle()).thenReturn(battle);
        return context;
    }

    private static List<String> lootData(CargoAPI loot, int expected) {
        ArgumentCaptor<SpecialItemData> items = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(loot, Mockito.times(expected)).addSpecial(items.capture(), Mockito.eq(1f));
        return items.getAllValues().stream().map(item -> {
            assertEquals(ItemData.ITEM_ID, item.getId());
            return item.getData();
        }).toList();
    }

    private static Random alwaysLucky() {
        return new Random() {
            @Override
            public float nextFloat() {
                return 0f;
            }
        };
    }

    private static FleetMemberAPI factionShip(BattleAPI battle, String id) {
        FleetMemberAPI member = warship(id, 100f);
        FactionAPI faction = mock(FactionAPI.class);
        when(faction.getId()).thenReturn("pirates");
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getFaction()).thenReturn(faction);
        when(battle.getSourceFleet(member)).thenReturn(fleet);
        return member;
    }

    @Test
    void aDestroyedNpcShipDropsNothingItCarried() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(flagship("wrecked"), flagship("framed", SECTION_ITEM_TAG)),
                List.of(flagship("crippled"))), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        luckyListener.reportEncounterLootGenerated(context(battle), loot);

        verify(loot, never()).addSpecial(any(), anyFloat());
    }

    @Test
    void aWonBattlesFactionDropGoesIntoThatBattlesLoot() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(factionShip(battle, "wrecked")),
                List.of(factionShip(battle, "crippled"))), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        luckyListener.reportEncounterLootGenerated(context(battle), loot);

        assertEquals(1, lootData(loot, 1).size());
    }

    @Test
    void aRecoveredShipStillCountsTowardsTheBattlesDrops() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        FleetMemberAPI crippled = factionShip(battle, "crippled");
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(), List.of(crippled)), 1f));
        luckyListener.reportShipsRecovered(List.of(crippled), null);
        CargoAPI loot = mock(CargoAPI.class);

        luckyListener.reportEncounterLootGenerated(context(battle), loot);

        assertEquals(1, lootData(loot, 1).size());
    }

    @Test
    void aWonBattleWithNoLootScreenDropsTheItemAsCargoPodsWhereTheEnemyFell() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        FleetMemberAPI wreck = factionShip(battle, "wrecked");
        CampaignFleetAPI enemyFleet = battle.getSourceFleet(wreck);
        when(enemyFleet.getContainingLocation()).thenReturn(battleSystem);
        when(enemyFleet.getLocation()).thenReturn(new Vector2f(-300f, 450f));
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(wreck), List.of()), 1f));

        luckyListener.reportBattleFinished(null, battle);

        assertEquals(1, lootData(battleCargo, 1).size());
        verify(pods.getCargo()).addAll(battleCargo);
        assertEquals(new Vector2f(-300f, 450f), pods.getLocation());
        verify(playerCargo, never()).addSpecial(any(), anyFloat());
    }

    @Test
    void aLostBattleDropsNothing() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        EngagementResultAPI result = engagement(battle, List.of(factionShip(battle, "wrecked")), List.of());
        when(result.didPlayerWin()).thenReturn(false);
        luckyListener.holdLoot(PlayerEngagement.of(result, 1f));

        luckyListener.reportBattleFinished(null, battle);

        verify(playerCargo, never()).addSpecial(any(), anyFloat());
        verify(battleSystem, never()).addCustomEntity(any(), any(), any(), any());
    }

    @Test
    void leavingABattleWithoutLootForgetsItsItemsSoRejoiningCannotDropThem() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(factionShip(battle, "wrecked")), List.of()), 1f));
        when(battle.isPlayerInvolved()).thenReturn(false);

        luckyListener.reportShownInteractionDialog(null);
        CargoAPI loot = mock(CargoAPI.class);
        luckyListener.reportEncounterLootGenerated(context(battle), loot);
        luckyListener.reportBattleFinished(null, battle);

        verify(loot, never()).addSpecial(any(), anyFloat());
        verify(battleSystem, never()).addCustomEntity(any(), any(), any(), any());
    }

    @Test
    void lootedItemsAreNotDeliveredAgainWhenTheBattleFinishes() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(factionShip(battle, "wrecked")), List.of()), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        luckyListener.reportEncounterLootGenerated(context(battle), loot);
        luckyListener.reportBattleFinished(null, battle);

        assertEquals(1, lootData(loot, 1).size());
        verify(battleSystem, never()).addCustomEntity(any(), any(), any(), any());
    }

    @Test
    void anotherBattlesLootNeverPicksUpThisBattlesItems() {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(factionShip(battle, "wrecked")), List.of()), 1f));
        CargoAPI otherLoot = mock(CargoAPI.class);

        luckyListener.reportEncounterLootGenerated(context(mock(BattleAPI.class)), otherLoot);
        CargoAPI loot = mock(CargoAPI.class);
        luckyListener.reportEncounterLootGenerated(context(battle), loot);

        verify(otherLoot, never()).addSpecial(any(), anyFloat());
        assertEquals(1, lootData(loot, 1).size());
    }

    private SotfAMemoryFEContext showFlashbackFight(BattleAPI battle) {
        SotfAMemoryFEContext flashback = mock(SotfAMemoryFEContext.class);
        when(flashback.getBattle()).thenReturn(battle);
        InteractionDialogPlugin fightPlugin = mock(InteractionDialogPlugin.class);
        when(fightPlugin.getContext()).thenReturn(flashback);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getPlugin()).thenReturn(fightPlugin);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);
        return flashback;
    }

    @ParameterizedTest(name = "loot screen shown: {0}")
    @ValueSource(booleans = {true, false})
    void aSecretsOfTheFrontierFlashbackFightDropsNothing(boolean lootScreenShown) {
        ItemLootListener luckyListener = new ItemLootListener(alwaysLucky());
        BattleAPI battle = mock(BattleAPI.class);
        SotfAMemoryFEContext flashback = showFlashbackFight(battle);
        luckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(factionShip(battle, "wrecked")), List.of()), 1f));
        CargoAPI lootScreen = mock(CargoAPI.class);

        if (lootScreenShown) {
            luckyListener.reportEncounterLootGenerated(flashback, lootScreen);
        } else {
            luckyListener.reportBattleFinished(null, battle);
        }

        verify(lootScreen, never()).addSpecial(any(), anyFloat());
        verify(battleSystem, never()).addCustomEntity(any(), any(), any(), any());
    }

    private static FleetMemberAPI warship(String id, float deploymentPoints) {
        return TestMember.member(id).deploymentPoints(deploymentPoints).build();
    }

    private static Random rollingAt(float roll) {
        return new Random() {
            @Override
            public float nextFloat() {
                return roll;
            }
        };
    }

    @Test
    void shipsBorrowedIntoAnotherFactionsFleetRollTheirOwnFactionsDropButNeverAGuaranteeMeantForThatFactionsFleets() throws Exception {
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "remnant_drop").put("kind", "MODSPEC_CACHE").put("rarity", "10"))
                .put(new JSONObject().put("id", "dweller_drop").put("kind", "MODSPEC_CACHE").put("rarity", "10")));
        FactionFleetDrops.register(TEST_DROPS, Map.of("remnant_drop", FactionFleetDrops.Source.forVolume("REDACTED", Set.of("remnant"), 1f, false),
                "dweller_drop", FactionFleetDrops.Source.forVolume("shrouded", Set.of("dweller"), 0.01f, true)));
        BattleAPI battle = mock(BattleAPI.class);
        FactionAPI anomalous = mock(FactionAPI.class);
        when(anomalous.getId()).thenReturn("exiledSector_dormant");
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.get(FleetFactions.MEMBER_FACTIONS_MEMORY_KEY)).thenReturn(Map.of("remnant_ship", "remnant", "dweller_ship", "dweller"));
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getFaction()).thenReturn(anomalous);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        FleetMemberAPI remnantShip = warship("remnant_ship", 100f);
        FleetMemberAPI dwellerShip = warship("dweller_ship", 100f);
        when(battle.getSourceFleet(remnantShip)).thenReturn(fleet);
        when(battle.getSourceFleet(dwellerShip)).thenReturn(fleet);
        ItemLootListener rollingListener = new ItemLootListener(rollingAt(0.4f));
        rollingListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(remnantShip), List.of(dwellerShip)), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        rollingListener.reportEncounterLootGenerated(context(battle), loot);

        List<String> dropped = lootData(loot, 1);
        assertEquals("remnant_drop", ItemData.parse(dropped.get(0)).definition().id());
    }

    @Test
    void wonBattlesAddPartsForTheEnemyDeploymentPointsDefeated() throws Exception {
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("drop", BattleLootRates.FEEDSTOCK_RATE).put("per_100_dp", "5").put("curve", "linear")
                        .put("difficulty_scaling", "1")));
        BattleLootRates.load();
        BattleAPI battle = mock(BattleAPI.class);
        listener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(warship("a", 120f)), List.of(warship("b", 80f))), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        listener.reportEncounterLootGenerated(context(battle), loot);

        verify(loot).addSpecial(MaterialItems.data(ItemDisassembly.FEEDSTOCK_ITEM_ID), 10);
    }

    @Test
    void wonBattlesDropCraftingMaterialsPerDeploymentPointAtTheLevelOneShareAndNoChartOnlyOnes() throws Exception {
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("drop", BattleLootRates.CRAFTING_ITEM_RATE).put("per_100_dp", "1").put("curve", "linear")
                        .put("difficulty_scaling", "0")));
        BattleLootRates.load();
        TestCsv.serve(game.settings(), "item", CraftingDrops.DATA_PATH, new JSONArray()
                .put(new JSONObject().put("item", "exiledSector_augmentation_nanoswarm").put("weight", "1").put("chart_only", "false"))
                .put(new JSONObject().put("item", "exiledSector_reforge_cipher").put("weight", "100").put("chart_only", "true")));
        CraftingDrops.load();
        ItemLootListener unluckyListener = new ItemLootListener(neverLucky());
        BattleAPI battle = mock(BattleAPI.class);
        unluckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(warship("a", 300f)), List.of(warship("b", 100f))), 1f));
        CargoAPI loot = mock(CargoAPI.class);

        unluckyListener.reportEncounterLootGenerated(context(battle), loot);

        verify(loot).addSpecial(MaterialItems.data("exiledSector_augmentation_nanoswarm"), 2);
        verify(loot, never()).addSpecial(Mockito.eq(MaterialItems.data("exiledSector_reforge_cipher")), anyFloat());
    }

    @Test
    void lostBattlesAddNoParts() {
        BattleAPI battle = mock(BattleAPI.class);
        EngagementResultAPI result = engagement(battle, List.of(warship("a", 200f)), List.of());
        when(result.didPlayerWin()).thenReturn(false);
        listener.holdLoot(PlayerEngagement.of(result, 1f));
        CargoAPI loot = mock(CargoAPI.class);

        listener.reportEncounterLootGenerated(context(battle), loot);

        verify(loot, never()).addSpecial(Mockito.any(), anyFloat());
    }

    private static List<SpecialItemData> starCharts(CargoAPI cargo) {
        ArgumentCaptor<SpecialItemData> specials = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(cargo, Mockito.atLeast(0)).addSpecial(specials.capture(), anyFloat());
        return specials.getAllValues().stream().filter(special -> ItemData.STAR_CHART_ITEM_ID.equals(special.getId())).toList();
    }

    @Test
    void wonBattlesRollStarChartsFromChartFleetsAtTheRunTierAndOutsideOnlyFromStrongEnemies() throws Exception {
        StarChartFixtures.registerShipped();
        TestChartDrops.use(game.settings(), new JSONArray()
                .put(new JSONObject().put("source", "chart_fleet").put("chance", String.valueOf(ChartFleetLoot.expectedFleetPoints(8, false) / 20f)))
                .put(new JSONObject().put("source", "battle").put("chance", "0.25").put("min_defeated_dp", "150").put("defeated_dp_per_tier", "100")
                        .put("max_tier", "6")));
        ChartRun run = new ChartRun("lootRun", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(8, "hegemony", "boss", 4, 6));
        run.recordArrival();
        ChartRuns.store(run);
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(system.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(true);
        when(system.getTags()).thenReturn(List.of(ChartIds.SYSTEM_TAG, ChartIds.runTag("lootRun")));
        CampaignFleetAPI playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(system);
        ItemLootListener chartListener = new ItemLootListener(new Random(1L), new Random(2L));

        BattleAPI strayBattle = mock(BattleAPI.class);
        chartListener.holdLoot(PlayerEngagement.of(engagement(strayBattle, List.of(warship("stray", 400f)), List.of()), 1f));
        CargoAPI strayLoot = mock(CargoAPI.class);
        chartListener.reportEncounterLootGenerated(context(strayBattle), strayLoot);
        assertEquals(List.of(), starCharts(strayLoot), "ships that are not from a chart fleet drop no charts inside the system");

        BattleAPI systemBattle = mock(BattleAPI.class);
        FleetMemberAPI guardShip = warship("a", 20f);
        CampaignFleetAPI guardFleet = ChartFleetFixtures.chartFleet("g1", "lootRun", 20f);
        when(systemBattle.getSourceFleet(guardShip)).thenReturn(guardFleet);
        chartListener.holdLoot(PlayerEngagement.of(engagement(systemBattle, List.of(guardShip), List.of()), 1f));
        CargoAPI systemLoot = mock(CargoAPI.class);
        chartListener.reportEncounterLootGenerated(context(systemBattle), systemLoot);
        List<SpecialItemData> systemCharts = starCharts(systemLoot);
        assertEquals(1, systemCharts.size());
        assertEquals(8, ItemData.ofStarChart(systemCharts.get(0)).preview().tier());

        when(playerFleet.getContainingLocation()).thenReturn(battleSystem);
        BattleAPI weakBattle = mock(BattleAPI.class);
        chartListener.holdLoot(PlayerEngagement.of(engagement(weakBattle, List.of(warship("b", 100f)), List.of()), 1f));
        CargoAPI weakLoot = mock(CargoAPI.class);
        chartListener.reportEncounterLootGenerated(context(weakBattle), weakLoot);
        assertEquals(List.of(), starCharts(weakLoot));

        BattleAPI strongBattle = mock(BattleAPI.class);
        chartListener.holdLoot(PlayerEngagement.of(engagement(strongBattle, List.of(warship("c", 200f), warship("d", 200f)), List.of()), 1f));
        chartListener.reportBattleFinished(null, strongBattle);
        List<SpecialItemData> strongCharts = starCharts(battleCargo);
        assertEquals(1, strongCharts.size());
        assertEquals(1, ItemData.ofStarChart(strongCharts.get(0)).preview().tier(), "ships without NPC trees count as level 0");
    }
    private static Random neverLucky() {
        return new Random() {
            @Override
            public float nextFloat() {
                return 0.999f;
            }
        };
    }

    private static List<String> hullItemsAdded(CargoAPI cargo) {
        ArgumentCaptor<SpecialItemData> specials = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(cargo, Mockito.atLeast(0)).addSpecial(specials.capture(), anyFloat());
        return specials.getAllValues().stream().filter(special -> ItemData.ITEM_ID.equals(special.getId())).map(SpecialItemData::getData)
                .toList();
    }

    private List<String> battleHullItems(int playerLevel, String treeTag) throws Exception {
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(playerLevel);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "test_bridge").put("section", "bridge").put("rarity", "10")
                .put("prefixes", "HULL_PERCENT:4:6")));
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, new JSONArray().put(new JSONObject().put("drop", "hull_item").put("per_100_dp", "3").put("curve", "linear")));
        BattleLootRates.load();
        ItemLootListener unluckyListener = new ItemLootListener(neverLucky());
        BattleAPI battle = mock(BattleAPI.class);
        FleetMemberAPI wreck = warship("wreck", 100f);
        if (treeTag != null) {
            when(wreck.getVariant().getTags()).thenReturn(List.of(treeTag));
        }
        unluckyListener.holdLoot(PlayerEngagement.of(engagement(battle, List.of(wreck), List.of()), 1f));
        CargoAPI loot = mock(CargoAPI.class);
        unluckyListener.reportEncounterLootGenerated(context(battle), loot);
        return hullItemsAdded(loot);
    }

    @Test
    void aWonBattleDropsHullItemsByTheDefeatedDeploymentPointsFromPlayerLevelFifteenAndABiggerEnemyTreeTurnsMoreTwoModifier()
            throws Exception {
        String thirtyNodeTree = "exiledSector_npcTree|generated|30|root" + ",n".repeat(30);
        int dropLevel = 15;
        game.luna().set(HullItemDropSetting.UNLOCK_LEVEL_FIELD_ID, dropLevel);
        HullItemDropSetting.reloadSettings();

        assertEquals(2, battleHullItems(dropLevel, null).size(), "a single-prefix bridge drops only the one-modifier share");
        assertEquals(1, battleHullItems(dropLevel, thirtyNodeTree).size());
        assertEquals(0, battleHullItems(dropLevel - 1, thirtyNodeTree).size());
    }
}
