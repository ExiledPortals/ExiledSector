package exiledsector.charts.anomaly.magneticstorm;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.FlareLuck;
import exiledsector.charts.anomaly.LiveAnomalyRuns;
import exiledsector.charts.anomaly.MagneticStorm;
import exiledsector.charts.anomaly.StellarFlares;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.Luck;
import exiledsector.items.modifier.LuckyRolls;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeomagneticSurgeLuckTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static final String PLATE = "surge_plate";
    private static final AppliedEffect SURGE_LINE = new AppliedEffect(ChartModifier.CHART_MAGNETIC_STORM_LUCKY_MODIFIERS, 1f);
    private static final AppliedEffect GOLDEN_HOUR_LINE = new AppliedEffect(ChartModifier.CHART_STELLAR_FLARES_LUCKY_ROLLS, 4f);

    @BeforeEach
    void setUp() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition(PLATE, HullItemType.ARMOR_PLATING)
                .prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 1f, 100f, 1f))
                .suffixes(PoolEntry.of(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 1f, 100f, 1f)).build()));
    }

    private static StarSystemAPI systemOf(List<AppliedEffect> treeLines, String... anomalyIds) {
        ChartRun run = LiveAnomalyRuns.run(LiveAnomalyRuns.SITE_TIER, anomalyIds);
        run.recordAtlasTreeLines(treeLines);
        ChartRuns.replace(run);
        StarSystemAPI system = mock(StarSystemAPI.class);
        when(system.getOptionalUniqueId()).thenReturn(ChartIds.systemId(LiveAnomalyRuns.RUN_ID));
        return system;
    }

    private static ItemData dropped(long seed) {
        return ItemData.rolled(ItemDefinitions.get(PLATE), seed, ItemRoll.withModifierCount(2));
    }

    private static Luck luckIn(StarSystemAPI system) {
        return FlareLuck.dropLuck(ChartRuns.liveIn(system));
    }

    @Test
    void theSurgeGivesFlareDropsAnotherLuckyModifierInAMagneticStorm() {
        StarSystemAPI system = systemOf(List.of(SURGE_LINE), MagneticStorm.ANOMALY_ID, StellarFlares.ANOMALY_ID);

        assertEquals(2, luckIn(system).luckyModifiers());
        for (long seed = 0L; seed < 50L; seed++) {
            ItemData item = dropped(seed);
            assertEquals(LuckyRolls.withLuck(item, new Luck(2, false, false, Luck.BASE_ROLLS), rolled -> false),
                    StellarFlares.INSTANCE.shapeDrop(game.sector(), item, system));
        }
    }

    @Test
    void goldenHourRollsTheSurgesLuckyModifiersAsOftenAsTheFlares() {
        StarSystemAPI system = systemOf(List.of(SURGE_LINE, GOLDEN_HOUR_LINE), MagneticStorm.ANOMALY_ID, StellarFlares.ANOMALY_ID);

        assertEquals(new Luck(2, false, false, 4), luckIn(system));
        int luckier = 0;
        for (long seed = 0L; seed < 50L; seed++) {
            ItemData item = dropped(seed);
            ItemData shaped = StellarFlares.INSTANCE.shapeDrop(game.sector(), item, system);
            assertEquals(LuckyRolls.withLuck(item, new Luck(2, false, false, 4), rolled -> false), shaped);
            luckier += shaped.equals(LuckyRolls.withLuck(item, new Luck(2, false, false, Luck.BASE_ROLLS), rolled -> false)) ? 0 : 1;
        }
        assertTrue(luckier > 0);
    }

    @Test
    void withoutTheLineOrTheStormFlareDropsKeepOneLuckyModifier() {
        StarSystemAPI calm = systemOf(List.of(), MagneticStorm.ANOMALY_ID, StellarFlares.ANOMALY_ID);
        assertEquals(1, luckIn(calm).luckyModifiers());
        ItemData item = dropped(3L);
        assertEquals(LuckyRolls.withLuck(item, new Luck(1, false, false, Luck.BASE_ROLLS), rolled -> false), StellarFlares.INSTANCE.shapeDrop(game.sector(), item, calm));

        StarSystemAPI stormless = systemOf(List.of(SURGE_LINE), StellarFlares.ANOMALY_ID);
        assertEquals(1, luckIn(stormless).luckyModifiers());
        assertEquals(LuckyRolls.withLuck(item, new Luck(1, false, false, Luck.BASE_ROLLS), rolled -> false), StellarFlares.INSTANCE.shapeDrop(game.sector(), item, stormless));
        assertEquals(Luck.NONE, luckIn(mock(StarSystemAPI.class)));
    }
}
