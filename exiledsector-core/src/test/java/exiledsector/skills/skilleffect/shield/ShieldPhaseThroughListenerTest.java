package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShieldPhaseThroughListenerTest {

    private static ShipAPI ship() {
        ShipAPI ship = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(ship.getMutableStats().getDynamic().getValue(ShieldPhaseThroughListener.ENERGY_CHANCE_PERCENT_KEY, 0f)).thenReturn(20f);
        when(ship.getMutableStats().getDynamic().getValue(ShieldPhaseThroughListener.BALLISTIC_CHANCE_PERCENT_KEY, 0f)).thenReturn(10f);
        return ship;
    }

    private static <T extends DamagingProjectileAPI> T projectile(Class<T> projectileClass, WeaponType weaponType,
                                                                  Map<String, Object> customData) {
        T projectile = mock(projectileClass);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(weaponType);
        when(projectile.getWeapon()).thenReturn(weapon);
        when(projectile.getCustomData()).thenReturn(customData);
        return projectile;
    }

    @Test
    void energyAndBallisticShotsUseTheirOwnChance() {
        ShieldPhaseThroughListener listener = new ShieldPhaseThroughListener(ship());

        assertEquals(20f, listener.chancePercent(projectile(DamagingProjectileAPI.class, WeaponType.ENERGY, Map.of())));
        assertEquals(10f, listener.chancePercent(projectile(DamagingProjectileAPI.class, WeaponType.BALLISTIC, Map.of())));
        assertEquals(0f, listener.chancePercent(projectile(DamagingProjectileAPI.class, WeaponType.MISSILE, Map.of())));
    }

    @Test
    void missilesBeamsAndShotsAlreadyPassedThroughNeverPhase() {
        ShieldPhaseThroughListener listener = new ShieldPhaseThroughListener(ship());

        assertEquals(0f, listener.chancePercent(projectile(MissileAPI.class, WeaponType.ENERGY, Map.of())));
        assertEquals(0f, listener.chancePercent(mock(BeamAPI.class)));
        assertEquals(0f, listener.chancePercent(projectile(DamagingProjectileAPI.class, WeaponType.ENERGY,
                Map.of(ShieldPhaseThroughListener.PHASED_THROUGH_KEY, true))));
    }
}
