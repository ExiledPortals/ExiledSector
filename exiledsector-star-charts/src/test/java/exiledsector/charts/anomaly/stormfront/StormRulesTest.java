package exiledsector.charts.anomaly.stormfront;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class StormRulesTest {

    private static ChartGenContext withEffect(ChartModifier effect, float value) {
        return ChartGenContext.none().withEffects(List.of(new ChartGenContext.AppliedEffect(effect, value)));
    }

    @Test
    void strikesHitHarderEachTier() {
        assertEquals(StormRules.STRIKE_DAMAGE, StormRules.strikeDamage(1));
        assertEquals(StormRules.STRIKE_EMP * (1f + 4f * StormRules.TIER_STEP), StormRules.strikeEmp(5), 0.01f);
        assertTrue(StormRules.strikeDamage(15) > StormRules.strikeDamage(14));
    }

    @Test
    void theChartLinesTuneTheStorm() {
        assertEquals(StormRules.LOOT_QUANTITY_PERCENT, StormRules.lootQuantityPercent(ChartGenContext.none()), 0.001f);
        assertEquals(StormRules.LOOT_QUANTITY_PERCENT + 50f, StormRules.lootQuantityPercent(withEffect(ChartModifier.CHART_STORM_FRONT_LOOT_QUANTITY_PERCENT, 50f)), 0.001f);
        assertEquals(StormRules.STRIKE_SECONDS / 2f, StormRules.strikeSeconds(2f), 0.001f);
        assertEquals(StormRules.BAND_WIDTH * 1.5f, StormRules.bandWidth(1.5f), 0.01f);
    }

    @Test
    void strikesSkipFightersPhasedShipsAndModules() {
        ShipAPI fighter = TestShip.fighter().build();
        ShipAPI phased = TestShip.cruiser().phased().build();
        ShipAPI station = TestShip.capital().build();
        ShipAPI module = TestShip.cruiser().build();
        when(module.getParentStation()).thenReturn(station);
        ShipAPI hulk = TestShip.capital().build();
        when(hulk.isHulk()).thenReturn(true);

        for (ShipAPI skipped : List.of(fighter, phased, module, hulk)) {
            assertFalse(StormStrikes.canBeStruck(skipped));
        }
        assertNull(StormStrikes.pickTarget(List.of(fighter, phased, module, hulk), new Random(1L)));
    }

    @Test
    void stormsStrikeEitherSideAndShuttlePodsToo() {
        ShipAPI enemy = TestShip.destroyer().enemy().build();
        ShipAPI shuttlePod = TestShip.frigate().build();
        when(shuttlePod.isShuttlePod()).thenReturn(true);

        assertTrue(StormStrikes.canBeStruck(enemy));
        assertTrue(StormStrikes.canBeStruck(shuttlePod));
    }

    @Test
    void largerHullsAreStruckMoreOften() {
        ShipAPI frigate = TestShip.frigate().build();
        ShipAPI capital = TestShip.capital().build();
        Map<ShipAPI, Integer> hits = new HashMap<>();
        Random random = new Random(5L);
        for (int strike = 0; strike < 5000; strike++) {
            hits.merge(StormStrikes.pickTarget(List.of(frigate, capital), random), 1, Integer::sum);
        }

        float weightRatio = StormRules.hullWeight(ShipAPI.HullSize.CAPITAL_SHIP) / StormRules.hullWeight(ShipAPI.HullSize.FRIGATE);
        assertEquals(weightRatio, hits.get(capital) / (float) hits.get(frigate), weightRatio / 8f);
    }

    @Test
    void strikesStartAShortWayFromTheirTarget() {
        Random random = new Random(2L);
        for (int strike = 0; strike < 100; strike++) {
            float distance = StormStrikes.origin(new Vector2f(100f, 100f), random).length();
            assertTrue(distance >= StormStrikes.MIN_ORIGIN_DISTANCE - 150f && distance <= StormStrikes.MAX_ORIGIN_DISTANCE + 150f);
        }
    }
}
