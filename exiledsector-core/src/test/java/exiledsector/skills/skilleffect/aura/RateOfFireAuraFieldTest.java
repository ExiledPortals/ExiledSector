package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateOfFireAuraFieldTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(int owner, Vector2f location, Map<String, Float> magnitudes) {
        return CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(owner).dynamic(magnitudes).alive().at(location).build();
    }

    private static RateOfFireAuraListener auraSource(float percent) {
        return new RateOfFireAuraListener(ship(0, new Vector2f(), Map.of(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, percent)));
    }

    @Test
    void onlyTheStrongestSourceAppliesToEachEnemyInRange() {
        ShipAPI enemy = ship(1, new Vector2f(RateOfFireAuraField.RANGE, 0f), Map.of());
        ShipAPI distantEnemy = ship(1, new Vector2f(RateOfFireAuraField.RANGE + 1f, 0f), Map.of());
        ShipAPI ally = ship(0, new Vector2f(), Map.of());
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(enemy, distantEnemy, ally).stream().filter(filter).toList();

        Map<ShipAPI, Float> penalties = RateOfFireAuraField.strongestPerTarget(List.of(auraSource(10f), auraSource(6f), auraSource(10f)), everyone);

        assertEquals(10f, penalties.get(enemy), EPSILON);
        assertFalse(penalties.containsKey(distantEnemy));
        assertFalse(penalties.containsKey(ally));
    }

    @Test
    void enemyFightersAndDronesAreSlowedToo() {
        ShipAPI fighter = ship(1, new Vector2f(), Map.of());
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI drone = ship(1, new Vector2f(), Map.of());
        when(drone.isDrone()).thenReturn(true);
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(fighter, drone).stream().filter(filter).toList();

        Map<ShipAPI, Float> penalties = RateOfFireAuraField.strongestPerTarget(List.of(auraSource(10f)), everyone);

        assertEquals(10f, penalties.get(fighter), EPSILON);
        assertEquals(10f, penalties.get(drone), EPSILON);
    }

    @Test
    void auraEffectAndAuraRangeScaleThePenaltyAndItsReach() {
        ShipAPI scaledSource = ship(0, new Vector2f(), Map.of(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, 10f,
                AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f, AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 20f));
        ShipAPI enemyBeyondBaseRange = ship(1, new Vector2f(RateOfFireAuraField.RANGE * 1.15f, 0f), Map.of());
        ShipAPI enemyBeyondScaledRange = ship(1, new Vector2f(RateOfFireAuraField.RANGE * 1.25f, 0f), Map.of());
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(enemyBeyondBaseRange, enemyBeyondScaledRange).stream().filter(filter).toList();

        Map<ShipAPI, Float> penalties = RateOfFireAuraField.strongestPerTarget(List.of(new RateOfFireAuraListener(scaledSource)), everyone);

        assertEquals(15f, penalties.get(enemyBeyondBaseRange), EPSILON);
        assertFalse(penalties.containsKey(enemyBeyondScaledRange));
    }

    @Test
    void thePenaltyMultipliesEveryWeaponRateOfFireAndClearsAgain() {
        ShipAPI enemy = mock(ShipAPI.class);
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat ballistic = new MutableStat(1f);
        MutableStat energy = new MutableStat(1f);
        MutableStat missile = new MutableStat(1f);
        when(enemy.getMutableStats()).thenReturn(stats);
        when(stats.getBallisticRoFMult()).thenReturn(ballistic);
        when(stats.getEnergyRoFMult()).thenReturn(energy);
        when(stats.getMissileRoFMult()).thenReturn(missile);

        RateOfFireAuraField.apply(enemy, 10f);

        assertEquals(0.9f, ballistic.getModifiedValue(), EPSILON);
        assertEquals(0.9f, energy.getModifiedValue(), EPSILON);
        assertEquals(0.9f, missile.getModifiedValue(), EPSILON);

        RateOfFireAuraField.remove(enemy);

        assertEquals(1f, ballistic.getModifiedValue(), EPSILON);
        assertEquals(1f, energy.getModifiedValue(), EPSILON);
        assertEquals(1f, missile.getModifiedValue(), EPSILON);
    }
}
