package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class GravityDragFieldTest {

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).collisionRadius(0f).build();
    }

    @Test
    void gravityDragMeasuresRangeToTheTargetsEdge() {
        ShipAPI bigEnemy = enemyAt(GravityDragField.RANGE);
        when(bigEnemy.getCollisionRadius()).thenReturn(300f);
        GravityDragField.ShipsNear everyone = (source, radius, filter) -> List.of(bigEnemy).stream().filter(filter).toList();

        float reduction = GravityDragField.reductionsFrom(List.of(dragSource("source", 5f, false)), everyone).get(bigEnemy);

        assertEquals(5f * 300f / GravityDragField.RANGE, reduction, 0.001f);
    }

    private static GravityDragListener dragSource(String id, float percent, boolean phased) {
        ShipAPI source = ship(id, 0, Map.of(GravityDragListener.TIMEFLOW_PERCENT_KEY, percent));
        when(source.isPhased()).thenReturn(phased);
        return new GravityDragListener(source);
    }

    private static ShipAPI enemyAt(float x) {
        ShipAPI enemy = ship("enemy", 1, Map.of());
        when(enemy.getLocation()).thenReturn(new Vector2f(x, 0f));
        return enemy;
    }

    @Test
    void gravityDragFallsWithDistanceAndDoublesWhilePhased() {
        ShipAPI near = enemyAt(0f);
        ShipAPI halfway = enemyAt(GravityDragField.RANGE / 2f);
        GravityDragField.ShipsNear everyone = (source, radius, filter) -> List.of(near, halfway).stream().filter(filter).toList();

        Map<ShipAPI, Float> calm = GravityDragField.reductionsFrom(List.of(dragSource("calm", 5f, false)), everyone);
        Map<ShipAPI, Float> phased = GravityDragField.reductionsFrom(List.of(dragSource("phased", 5f, true)), everyone);

        assertEquals(5f, calm.get(near), 0.001f);
        assertEquals(2.5f, calm.get(halfway), 0.001f);
        assertEquals(10f, phased.get(near), 0.001f);
    }

    @Test
    void auraEffectScalesTheDragAndAuraRangeStretchesItsFalloff() {
        ShipAPI source = ship("scaled", 0, Map.of(GravityDragListener.TIMEFLOW_PERCENT_KEY, 4f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 50f));
        ShipAPI halfway = enemyAt(GravityDragField.RANGE * 0.75f);
        ShipAPI atBaseRange = enemyAt(GravityDragField.RANGE);
        GravityDragField.ShipsNear everyone = (field, radius, filter) -> List.of(halfway, atBaseRange).stream().filter(filter).toList();

        Map<ShipAPI, Float> reductions = GravityDragField.reductionsFrom(List.of(new GravityDragListener(source)), everyone);

        assertEquals(3f, reductions.get(halfway), 0.001f);
        assertEquals(2f, reductions.get(atBaseRange), 0.001f);
    }

    @Test
    void thePhasedOnlyDragAddsOnTopOfTheNodeOnlyWhilePhased() {
        ShipAPI calm = ship("calm", 0, Map.of(GravityDragListener.PHASED_TIMEFLOW_PERCENT_KEY, 12f));
        ShipAPI phased = ship("phased", 0, Map.of(GravityDragListener.PHASED_TIMEFLOW_PERCENT_KEY, 12f));
        when(phased.isPhased()).thenReturn(true);
        ShipAPI both = ship("both", 0, Map.of(GravityDragListener.TIMEFLOW_PERCENT_KEY, 5f, GravityDragListener.PHASED_TIMEFLOW_PERCENT_KEY, 12f));
        when(both.isPhased()).thenReturn(true);

        assertEquals(0f, new GravityDragListener(calm).reductionPercentAtPointBlank());
        assertEquals(12f, new GravityDragListener(phased).reductionPercentAtPointBlank(), 0.001f);
        assertEquals(22f, new GravityDragListener(both).reductionPercentAtPointBlank(), 0.001f);
    }

    @Test
    void gravityDragFromManySourcesIsCappedPerShip() {
        ShipAPI near = enemyAt(0f);
        GravityDragField.ShipsNear everyone = (source, radius, filter) -> List.of(near).stream().filter(filter).toList();
        List<GravityDragListener> sources = List.of(dragSource("a", 5f, true), dragSource("b", 5f, true), dragSource("c", 5f, true));

        assertEquals(GravityDragField.MAX_TOTAL_REDUCTION_PERCENT, GravityDragField.reductionsFrom(sources, everyone).get(near), 0.001f);
    }

    @Test
    void gravityDragSharesItsCapWithNightcrossOwnHullMod() {
        float cap = GravityDragField.MAX_TOTAL_REDUCTION_PERCENT;
        assertEquals(cap * 0.7f, GravityDragField.combinedPercent(cap * 0.2f, cap * 0.5f), 0.001f);
        assertEquals(cap, GravityDragField.combinedPercent(cap * 0.8f, cap * 0.8f), 0.001f);

        float ownMult = GravityDragField.ownTimeMult(cap * 0.8f, cap * 0.8f);
        assertEquals(1f - cap / 100f, ownMult * (1f - cap * 0.8f / 100f), 0.0001f);
        assertEquals(1f - cap * 0.2f / 100f, GravityDragField.ownTimeMult(cap * 0.2f, 0f), 0.0001f);
    }

    @Test
    void gravityDragLeavesAlliesFightersAndHulksAlone() {
        ShipAPI ally = ship("ally", 0, Map.of());
        ShipAPI fighter = enemyAt(0f);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI hulk = enemyAt(0f);
        when(hulk.isHulk()).thenReturn(true);
        GravityDragField.ShipsNear everyone = (source, radius, filter) -> List.of(ally, fighter, hulk).stream().filter(filter).toList();

        assertTrue(GravityDragField.reductionsFrom(List.of(dragSource("source", 5f, false)), everyone).isEmpty());
    }

    @Test
    void thePlayerStatusShowsOnlyOurShareSoItDoesNotRepeatNightcrossOwnDragIcon() {
        float cap = GravityDragField.MAX_TOTAL_REDUCTION_PERCENT;
        assertEquals(cap * 0.2f, GravityDragField.shownPercent(cap * 0.2f, 0f), 0.001f);
        assertEquals(cap * 0.2f, GravityDragField.shownPercent(cap * 0.2f, cap * 0.5f), 0.001f);
        assertEquals(cap * 0.2f, GravityDragField.shownPercent(cap * 0.8f, cap * 0.8f), 0.001f);
        assertEquals(0f, GravityDragField.shownPercent(cap * 0.2f, cap * 1.2f), 0.001f);
    }
}
