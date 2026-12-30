package exiledsector.effects;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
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
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemLootListenerTest {

    private static final String TAG = "exiledSector_npcTree|generated|1|root,socket_1|sockets:socket_1=npc:volume_subroutine/12";
    private static final String TEST_DROPS = "test_drops";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private CargoAPI playerCargo;

    @BeforeEach
    void setUp() throws Exception {
        playerCargo = game.cargo();
        game.playerFleetData();
        SkillType rootType = new SkillType.Builder("root_type", "root", "a.png", SkillTier.ROOT).build();
        SkillType sectionKind = new SkillType.Builder("socket", "socket", "a.png", SkillTier.SOCKET).build();
        SkillTree.registerType(rootType);
        SkillTree.registerType(sectionKind);
        SkillTree.register(new SkillNode("root", rootType, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("socket_1", sectionKind, List.of("root"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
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
        verify(playerCargo, never()).addSpecial(any(), anyFloat());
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
        verify(playerCargo, never()).addSpecial(any(), anyFloat());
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

    private static FleetMemberAPI warship(String id, float deploymentPoints) {
        return TestMember.member(id).deploymentPoints(deploymentPoints).build();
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

        when(playerFleet.getContainingLocation()).thenReturn(mock(LocationAPI.class));
        BattleAPI weakBattle = mock(BattleAPI.class);
        chartListener.holdLoot(PlayerEngagement.of(engagement(weakBattle, List.of(warship("b", 100f)), List.of()), 1f));
        CargoAPI weakLoot = mock(CargoAPI.class);
        chartListener.reportEncounterLootGenerated(context(weakBattle), weakLoot);
        assertEquals(List.of(), starCharts(weakLoot));

        BattleAPI strongBattle = mock(BattleAPI.class);
        chartListener.holdLoot(PlayerEngagement.of(engagement(strongBattle, List.of(warship("c", 200f), warship("d", 200f)), List.of()), 1f));
        chartListener.reportBattleFinished(null, strongBattle);
        List<SpecialItemData> strongCharts = starCharts(playerCargo);
        assertEquals(1, strongCharts.size());
        assertEquals(1, ItemData.ofStarChart(strongCharts.get(0)).preview().tier(), "ships without NPC trees count as level 0");
    }
}
