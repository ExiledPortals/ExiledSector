package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.unlocked.UnlockedItemDrops;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.items.weapon.UnlockedWeapons;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetFittings;
import exiledsector.loot.FleetLootRules;
import exiledsector.loot.FleetLoss;
import exiledsector.loot.Loot;
import exiledsector.loot.LootMultipliers;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UnlockedItemLootSourceTest {

    private static final int ROLLS = 100000;
    private static final Map<String, Integer> LOST_MORTARS = Map.of("lightmortar", 2);
    private static final FleetLootRules CHART_FLEET = FleetLootRules.ownLedger(LootMultipliers.NONE);
    private static final FleetLootRules CHART_FLEET_WITH_DOUBLE_QUANTITY = FleetLootRules.ownLedger(
            LootMultipliers.NONE.withChances(ItemChances.BASE.plusPercent(DropType.UNLOCKED_WEAPON, 100f)));

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI lightMortar = TestWeaponSpec.weapon("lightmortar").ordnancePoints(4f).build();
    private final MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);

    @BeforeEach
    void setUp() throws Exception {
        UnlockedWeaponFixtures.installDroppable(lightMortar);
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, ProjectFiles.csvRows(BattleLootRates.DATA_PATH));
        BattleLootRates.load();
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(playerStats.getLevel()).thenReturn(10);
    }

    private static FleetFittings fleet(FleetLootRules rules, Map<String, Integer> lostWeapons) {
        return new FleetFittings(new FleetLoss(100f, 1f, 1f, rules, 1f), "hegemony", lostWeapons, Map.of());
    }

    private static double meanDrops(FleetFittings fleet, float levelScaledShare) {
        Random random = new Random(1L);
        int dropped = 0;
        for (int roll = 0; roll < ROLLS; roll++) {
            dropped += UnlockedItemDrops.rollBattle(UnlockedWeapons.CATALOGUE, List.of(fleet), levelScaledShare, definition -> true, random).size();
        }
        return dropped / (double) ROLLS;
    }

    private BattleLoot wonBattleAgainst(float deploymentPoints) {
        CampaignFleetAPI enemyFleet = mock(CampaignFleetAPI.class);
        FleetMemberAPI lostShip = TestMember.member().deploymentPoints(deploymentPoints)
                .variant(TestVariant.variant().weapon("WS0001", lightMortar).build()).build();
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));
        battle.losses().record(new BattleEngagement(member -> enemyFleet, 1f, 0f, List.of(lostShip)), anyFleet -> FleetLootRules.LEVEL_SCALED);
        battle.setPlayerWon(true);
        return battle;
    }

    @Test
    void theShippedRateIsFiveInAThousandPerHundredDeploymentPointsForAChartFleetAndAtTheTopLevelShare() {
        BattleLootRates.Rate rate = BattleLootRates.rate(UnlockedWeapons.RATE_ID);

        assertEquals(0.005f, rate.per100DeploymentPoints(), 1e-6f);
        assertEquals(0.005, meanDrops(fleet(CHART_FLEET, LOST_MORTARS), 0.5f), 0.001);
        assertEquals(0.005, meanDrops(fleet(FleetLootRules.LEVEL_SCALED, LOST_MORTARS), 1f), 0.001);
    }

    @Test
    void outsideChartsTheLevelShareScalesHowManyDrop() {
        double atTopLevel = meanDrops(fleet(FleetLootRules.LEVEL_SCALED, LOST_MORTARS), 1f);
        double atLevelOne = meanDrops(fleet(FleetLootRules.LEVEL_SCALED, LOST_MORTARS), 0.5f);

        assertEquals(0.5, atLevelOne / atTopLevel, 0.1);
    }

    @Test
    void aChartFleetsItemQuantityReachesItsDropsThroughItsLootRules() {
        double plain = meanDrops(fleet(CHART_FLEET, LOST_MORTARS), 0.5f);
        double doubled = meanDrops(fleet(CHART_FLEET_WITH_DOUBLE_QUANTITY, LOST_MORTARS), 0.5f);

        assertEquals(2.0, doubled / plain, 0.3);
    }

    @Test
    void aFleetThatLostNoWeaponThatCanBeUnlockedDropsNone() {
        assertEquals(0.0, meanDrops(fleet(CHART_FLEET_WITH_DOUBLE_QUANTITY, Map.of()), 1f));
    }

    @Test
    void aWonBattleDropsWeaponsBuiltOnWhatTheDefeatedFleetsLost() {
        Loot loot = UnlockedItemLootSource.battleDrops(wonBattleAgainst(100000f));

        assertFalse(loot.items().isEmpty());
    }

    @Test
    void nothingDropsBelowTheUnlockLevel() {
        game.luna().set(UnlockedItemsSettings.DROP_LEVEL_FIELD_ID, 12);
        UnlockedItemsSettings.reload();

        assertSame(Loot.NONE, UnlockedItemLootSource.battleDrops(wonBattleAgainst(100000f)));

        when(playerStats.getLevel()).thenReturn(12);

        assertFalse(UnlockedItemLootSource.battleDrops(wonBattleAgainst(100000f)).items().isEmpty());
    }

    @Test
    void nothingDropsWhenTheDomainIsSwitchedOffOrTheBattleWasLost() {
        BattleLoot lost = wonBattleAgainst(100000f);
        lost.setPlayerWon(false);

        assertSame(Loot.NONE, UnlockedItemLootSource.battleDrops(lost));

        game.luna().set(UnlockedItemsSettings.ENABLED_FIELD_ID, false);
        UnlockedItemsSettings.reload();

        assertSame(Loot.NONE, UnlockedItemLootSource.battleDrops(wonBattleAgainst(100000f)));
    }
}
