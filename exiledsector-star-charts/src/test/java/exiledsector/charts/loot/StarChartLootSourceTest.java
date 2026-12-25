package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.CargoPodsEntityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.loot.LootPods;
import org.lwjgl.util.vector.Vector2f;
import exiledsector.charts.anomaly.DenseNebula;
import exiledsector.charts.anomaly.settlingdust.SettlingDust;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.magneticstorm.MagneticStorm;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.Luck;
import exiledsector.items.modifier.LuckyRolls;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.DropOrigin;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarChartLootSourceTest {

    private static final String PLATE = "flare_plate";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final FakeChartContentEngine tags = new FakeChartContentEngine();

    @BeforeEach
    void setUp() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition(PLATE, HullItemType.ARMOR_PLATING)
                .prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 1f, 100f, 1f))
                .suffixes(PoolEntry.of(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 1f, 100f, 1f)).build()));
    }

    private static BattleLoot battle(boolean won) {
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));
        battle.setPlayerWon(won);
        return battle;
    }

    private static ItemData dropped(long seed) {
        return ItemData.rolled(ItemDefinitions.get(PLATE), seed, ItemRoll.withModifierCount(2));
    }

    @Test
    void podsDroppedInsideALiveChartSystemAreTaggedToItsRunAndNeverExpireWhileOthersExpire() {
        StarSystemAPI chartSystem = LiveAnomalyRuns.systemWith();
        CustomCampaignEntityAPI chartPods = podsLandingIn(chartSystem);
        LocationAPI elsewhere = mock(LocationAPI.class);
        when(elsewhere.getId()).thenReturn("elsewhere");
        CustomCampaignEntityAPI elsewherePods = podsLandingIn(elsewhere);

        LootPods.drop(chartSystem, new Vector2f(), mock(CargoAPI.class));
        LootPods.drop(elsewhere, new Vector2f(), mock(CargoAPI.class));

        assertTrue(ChartIds.belongsToRun(chartPods, ChartRuns.currentOrNull().runId()));
        verify((CargoPodsEntityPlugin) chartPods.getCustomPlugin()).setNeverExpire(true);
        verify((CargoPodsEntityPlugin) elsewherePods.getCustomPlugin(), never()).setNeverExpire(true);
    }

    private CustomCampaignEntityAPI podsLandingIn(LocationAPI location) {
        CustomCampaignEntityAPI pods = tags.tagged(mock(CustomCampaignEntityAPI.class));
        when(pods.getLocation()).thenReturn(new Vector2f());
        when(pods.getVelocity()).thenReturn(new Vector2f());
        when(pods.getCargo()).thenReturn(mock(CargoAPI.class));
        when(pods.getCustomPlugin()).thenReturn(mock(CargoPodsEntityPlugin.class));
        when(pods.getContainingLocation()).thenReturn(location);
        when(location.addCustomEntity(any(), any(), eq(Entities.CARGO_PODS), any())).thenReturn(pods);
        return pods;
    }

    @Test
    void onlyAFoughtBattleThePlayerWonCountsForTheRunsAnomalies() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(DenseNebula.ANOMALY_ID);
        BattleLoot unfought = battle(true);
        unfought.markUnfought();

        StarChartLootSource.recordWin(battle(false), system);
        StarChartLootSource.recordWin(unfought, system);
        assertEquals(0, SettlingDust.stacks(ChartRuns.currentOrNull()));

        StarChartLootSource.recordWin(battle(true), system);
        assertEquals(1, SettlingDust.stacks(ChartRuns.currentOrNull()));
    }

    @Test
    void everyItemDroppedInAStellarFlaresSystemIsLucky() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(MagneticStorm.ANOMALY_ID, StellarFlares.ANOMALY_ID);
        int changed = 0;
        for (long seed = 0L; seed < 50L; seed++) {
            ItemData item = dropped(seed);
            ItemData lucky = LuckyRolls.withLuck(item, new Luck(1, false, false, Luck.BASE_ROLLS), rolled -> false);

            assertEquals(lucky, StarChartLootSource.INSTANCE.shape(item, DropOrigin.ANYWHERE, system));
            assertEquals(lucky, StarChartLootSource.INSTANCE.shape(item, DropOrigin.BATTLE, system));
            changed += lucky.equals(item) ? 0 : 1;
        }
        assertTrue(changed > 0);
    }

    @Test
    void theFlaresTreeLinesShapeEveryDropInTheSystem() {
        StarSystemAPI system = LiveAnomalyRuns.systemWith(StellarFlares.ANOMALY_ID);
        ChartRuns.currentOrNull().recordAtlasTreeLines(List.of(new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_ALL_LUCKY, 1f),
                new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_ROLLS, 4f)));
        for (long seed = 0L; seed < 20L; seed++) {
            ItemData item = dropped(seed);

            assertEquals(LuckyRolls.withLuck(item, new Luck(1, true, false, 4), rolled -> false), StarChartLootSource.INSTANCE.shape(item, DropOrigin.ANYWHERE, system));
        }
    }

    @Test
    void itemsDroppedWithoutTheFlaresAreLeftAsTheyAre() {
        StarSystemAPI calm = LiveAnomalyRuns.systemWith(MagneticStorm.ANOMALY_ID);
        StarSystemAPI outside = mock(StarSystemAPI.class);
        for (long seed = 0L; seed < 20L; seed++) {
            ItemData item = dropped(seed);

            assertSame(item, StarChartLootSource.INSTANCE.shape(item, DropOrigin.ANYWHERE, calm));
            assertSame(item, StarChartLootSource.INSTANCE.shape(item, DropOrigin.ANYWHERE, outside));
        }
    }
}
