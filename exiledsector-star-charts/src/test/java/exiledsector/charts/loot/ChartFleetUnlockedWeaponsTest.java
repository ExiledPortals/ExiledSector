package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTraits;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.items.weapon.UnlockedWeaponDefinitions;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropOrigin;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChartFleetUnlockedWeaponsTest {

    private static final String RUN_ID = "weaponRun";
    private static final int ROLLS = 20000;
    private static final Map<String, Integer> LOST_MORTARS = Map.of("lightmortar", 2);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").ordnancePoints(4f).build());
        TestCsv.serve(game.settings(), "drop", BattleLootRates.DATA_PATH, ProjectFiles.csvRows(BattleLootRates.DATA_PATH));
        BattleLootRates.load();
        sector = game.sector();
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(10);
        when(sector.getPlayerStats()).thenReturn(playerStats);
    }

    private int weaponsDropped(ChartLootContext loot, Map<String, Integer> lostWeapons) {
        Random random = new Random(1L);
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        ChartFleetLoot.Battle battle = new ChartFleetLoot.Battle(100f, 1f, List.of(), 1f, lostWeapons);
        int dropped = 0;
        for (int i = 0; i < ROLLS; i++) {
            dropped += ChartFleetLoot.unlockedWeapons(sector, fleet, loot, 100f, battle, random).items().size();
        }
        return dropped;
    }

    private static long weaponItems(Loot loot) {
        return loot.items().stream().map(ItemData::definition).filter(definition -> definition != null && definition.type() == ItemType.WEAPON).count();
    }

    @Test
    void theShippedRateIsTwoInAHundredPerHundredDeploymentPointsDestroyed() {
        BattleLootRates.Rate rate = BattleLootRates.rate(ChartFleetLoot.UNLOCKED_WEAPON_RATE);

        assertEquals(0.02f, rate.per100DeploymentPoints(), 1e-6f);
        assertEquals(0.02, weaponsDropped(new ChartLootContext(ChartGenContext.none(), 5), LOST_MORTARS) / (double) ROLLS, 0.003);
    }

    @Test
    void itemQuantityRaisesHowManyDrop() {
        ChartLootContext doubled = new ChartLootContext(ChartGenContext.none(), 5).plusQuantityPercent(100f);

        assertEquals(0.04, weaponsDropped(doubled, LOST_MORTARS) / (double) ROLLS, 0.004);
    }

    @Test
    void aFleetThatLostNoWeaponThatCanBeUnlockedDropsNone() {
        assertEquals(0, weaponsDropped(new ChartLootContext(ChartGenContext.none(), 5), Map.of()));
    }

    @Test
    void aLiveRunsChartFleetRollsUnlockedWeaponsWithItsOtherLoot() {
        ChartRun run = new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(5, "hegemony", "boss", 4, 6));
        run.recordArrival();
        ChartRuns.store(run);
        CampaignFleetAPI fleet = ChartFleetFixtures.chartFleet("guard", RUN_ID, 100000f);

        Loot loot = ChartFleetLoot.roll(sector, fleet, run, new ChartLootContext(ChartGenContext.none(), run.tier()), 100000f,
                new ChartFleetLoot.Battle(3000f, 1f, List.of(), 1f, LOST_MORTARS), new Random(1L));

        assertEquals(20.0, weaponItems(loot), 12.0);
    }

    @Test
    void biomesAndAnomaliesDoNotShapeAnUnlockedWeapon() {
        ItemDefinition common = UnlockedWeaponDefinitions.forRarity(ItemRarity.COMMON);
        ItemData weapon = ItemData.rolled(common, 1L).withTraits(ItemTraits.ofBaseWeapon("lightmortar"));

        assertSame(weapon, StarChartLootSource.INSTANCE.shape(weapon, DropOrigin.BATTLE, mock(LocationAPI.class)));
    }
}
