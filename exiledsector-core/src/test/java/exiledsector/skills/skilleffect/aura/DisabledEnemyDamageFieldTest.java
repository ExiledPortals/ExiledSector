package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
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

class DisabledEnemyDamageFieldTest {

    private static final float EPSILON = 1e-4f;

    private static DisabledEnemyDamageListener auraSource(Map<String, Float> magnitudes) {
        return new DisabledEnemyDamageListener(CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(0)
                .dynamic(magnitudes).alive().at(new Vector2f()).build());
    }

    private static ShipAPI enemyAt(float distance, boolean weaponDisabled) {
        ShipAPI enemy = CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).owner(1).alive()
                .at(new Vector2f(distance, 0f)).build();
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.isDisabled()).thenReturn(weaponDisabled);
        when(enemy.getAllWeapons()).thenReturn(List.of(weapon));
        return enemy;
    }

    @Test
    void onlyEnemiesInRangeWithADisabledPartTakeIncreasedDamage() {
        ShipAPI disabledEnemy = enemyAt(DisabledEnemyDamageField.RANGE, true);
        ShipAPI intactEnemy = enemyAt(0f, false);
        ShipAPI distantEnemy = enemyAt(DisabledEnemyDamageField.RANGE + 1f, true);
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(disabledEnemy, intactEnemy, distantEnemy).stream().filter(filter).toList();

        Map<ShipAPI, Float> increases = DisabledEnemyDamageField.strongestPerTarget(
                List.of(auraSource(Map.of(DisabledEnemyDamageListener.DAMAGE_TAKEN_PERCENT_KEY, 15f))), everyone);

        assertEquals(15f, increases.get(disabledEnemy), EPSILON);
        assertFalse(increases.containsKey(intactEnemy));
        assertFalse(increases.containsKey(distantEnemy));
    }

    @Test
    void auraEffectAndAuraRangeScaleTheIncreaseAndItsReach() {
        ShipAPI enemyBeyondBaseRange = enemyAt(DisabledEnemyDamageField.RANGE * 1.15f, true);
        ShipAPI enemyBeyondScaledRange = enemyAt(DisabledEnemyDamageField.RANGE * 1.25f, true);
        AuraField.ShipsNear everyone = (source, radius, filter) -> List.of(enemyBeyondBaseRange, enemyBeyondScaledRange).stream().filter(filter).toList();

        Map<ShipAPI, Float> increases = DisabledEnemyDamageField.strongestPerTarget(List.of(auraSource(Map.of(
                DisabledEnemyDamageListener.DAMAGE_TAKEN_PERCENT_KEY, 10f, AuraSourceListener.AURA_EFFECT_PERCENT_KEY, 50f,
                AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY, 20f))), everyone);

        assertEquals(15f, increases.get(enemyBeyondBaseRange), EPSILON);
        assertFalse(increases.containsKey(enemyBeyondScaledRange));
    }
}
