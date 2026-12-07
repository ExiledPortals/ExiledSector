package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import com.fs.starfarer.api.loading.ProjectileSpawnType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.Random;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static exiledsector.skills.skilleffect.TestHits.rolling;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShieldHitCancelTest {

    private static final BiFunction<ShipAPI, Random, DamageTakenModifier> DEFLECTION = ShieldDeflectionListener::new;
    private static final BiFunction<ShipAPI, Random, DamageTakenModifier> PHASE_THROUGH = ShieldPhaseThroughListener::new;

    private static ShipAPI shieldedShip() {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getMutableStats().getDynamic().getValue(ShieldDeflectionListener.CHANCE_PERCENT_KEY, 0f)).thenReturn(5f);
        when(ship.getMutableStats().getDynamic().getValue(ShieldPhaseThroughListener.ENERGY_CHANCE_PERCENT_KEY, 0f)).thenReturn(20f);
        return ship;
    }

    private static DamagingProjectileAPI energyBolt() {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(WeaponType.ENERGY);
        when(projectile.getWeapon()).thenReturn(weapon);
        when(projectile.getSpawnType()).thenReturn(ProjectileSpawnType.PLASMA);
        when(projectile.getCustomData()).thenReturn(new HashMap<>());
        return projectile;
    }

    static Stream<Arguments> shieldHits() {
        return Stream.of(
                Arguments.of("deflection: a successful roll deflects the shot for no flux", DEFLECTION, 0.04f, true, true,
                        ShieldDeflectionListener.DEFLECT_MOD_ID),
                Arguments.of("deflection: a failed roll", DEFLECTION, 0.06f, true, true, null),
                Arguments.of("deflection: a hull hit", DEFLECTION, 0f, false, true, null),
                Arguments.of("deflection: a hit on another ship", DEFLECTION, 0f, true, false, null),
                Arguments.of("phase-through: a successful roll on a shield hit cancels the damage", PHASE_THROUGH, 0.1f, true, true,
                        ShieldPhaseThroughListener.PHASE_THROUGH_MOD_ID),
                Arguments.of("phase-through: a failed roll", PHASE_THROUGH, 0.5f, true, true, null),
                Arguments.of("phase-through: a hull hit", PHASE_THROUGH, 0.1f, false, true, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shieldHits")
    void onlyASuccessfulRollOnTheOwnersShieldCancelsTheHit(String name, BiFunction<ShipAPI, Random, DamageTakenModifier> listenerFactory,
                                                           float roll, boolean shieldHit, boolean hitsOwner, String expectedModId) {
        ShipAPI ship = shieldedShip();
        ShipAPI target = hitsOwner ? ship : shieldedShip();
        DamageAPI hit = damage();

        String modId = listenerFactory.apply(ship, rolling(roll)).modifyDamageTaken(energyBolt(), target, hit, null, shieldHit);

        assertEquals(expectedModId, modId);
        if (expectedModId == null) {
            verify(hit.getModifier(), never()).modifyMult(anyString(), anyFloat());
        } else {
            verify(hit.getModifier()).modifyMult(expectedModId, 0f);
        }
    }
}
