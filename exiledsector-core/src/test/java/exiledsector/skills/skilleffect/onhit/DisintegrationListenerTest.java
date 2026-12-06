package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.weapon.BallisticAsEnergy;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.onhit.ArmorDecayTargets.armoredTarget;
import static exiledsector.skills.skilleffect.onhit.ArmorDecayTargets.decay;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DisintegrationListenerTest {

    private static ShipAPI shipWithDynamicValue(String key, float value) {
        return TestShip.ship().dynamic(key, value).build();
    }

    private static DamagingProjectileAPI projectileFrom(WeaponAPI.WeaponType type) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(type);
        DamagingProjectileAPI proj = mock(DamagingProjectileAPI.class);
        when(proj.getWeapon()).thenReturn(weapon);
        return proj;
    }

    @Test
    void disintegrationStripsExtraArmorAroundAnEnergyHitOverFiveSeconds() {
        ShipAPI ship = shipWithDynamicValue(DisintegrationListener.ARMOR_DAMAGE_PERCENT_KEY, 50f);
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI target = armoredTarget(grid, point, 1);
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(300f);

        String modId = new DisintegrationListener(ship).modifyDamageDealt(
                projectileFrom(WeaponAPI.WeaponType.ENERGY), target, damage, point, false);

        assertEquals(null, modId);
        verify(grid, never()).setArmorValue(anyInt(), anyInt(), anyFloat());
        ArmorDecay armorDecay = decay(target);
        armorDecay.advance(DisintegrationListener.STRIP_SECONDS / 2f);
        verify(grid).setArmorValue(2, 2, 95f);
        armorDecay.advance(DisintegrationListener.STRIP_SECONDS);
        verify(grid, times(2)).setArmorValue(2, 2, 95f);
        armorDecay.advance(1f);
        verify(grid, times(2)).setArmorValue(2, 2, 95f);
        verify(grid, times(2)).setArmorValue(0, 1, 97.5f);
        verify(grid, never()).setArmorValue(eq(0), eq(0), anyFloat());
        verify(target, times(2)).syncWithArmorGridState();
    }

    @Test
    void disintegrationIgnoresShieldHitsAndNonEnergyWeapons() {
        ShipAPI ship = shipWithDynamicValue(DisintegrationListener.ARMOR_DAMAGE_PERCENT_KEY, 50f);
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI target = armoredTarget(grid, point, 1);
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(300f);
        DisintegrationListener listener = new DisintegrationListener(ship);

        listener.modifyDamageDealt(projectileFrom(WeaponAPI.WeaponType.ENERGY), target, damage, point, true);
        listener.modifyDamageDealt(projectileFrom(WeaponAPI.WeaponType.BALLISTIC), target, damage, point, false);

        verify(grid, never()).setArmorValue(anyInt(), anyInt(), anyFloat());
    }

    @Test
    void disintegrationAlsoStripsAlliedArmor() {
        ShipAPI ship = shipWithDynamicValue(DisintegrationListener.ARMOR_DAMAGE_PERCENT_KEY, 50f);
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI ally = armoredTarget(grid, point, 0);
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(300f);

        new DisintegrationListener(ship).modifyDamageDealt(projectileFrom(WeaponAPI.WeaponType.ENERGY), ally, damage, point, false);

        verify(ally).addListener(any());
    }

    @Test
    void disintegrationStripsArmorAroundBallisticHitsWhileBallisticCountsAsEnergy() {
        ShipAPI ship = shipWithDynamicValue(DisintegrationListener.ARMOR_DAMAGE_PERCENT_KEY, 50f);
        ship.getMutableStats().getDynamic().getMod(BallisticAsEnergy.KEY).modifyFlat("fafnir", 1f);
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI target = armoredTarget(grid, point, 1);
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(300f);
        DamagingProjectileAPI ballisticShot = projectileFrom(WeaponAPI.WeaponType.BALLISTIC);
        when(ballisticShot.getWeapon().getShip()).thenReturn(ship);

        new DisintegrationListener(ship).modifyDamageDealt(ballisticShot, target, damage, point, false);
        decay(target).advance(DisintegrationListener.STRIP_SECONDS);

        verify(grid).setArmorValue(2, 2, 90f);
    }

    @Test
    void ballisticDisintegrationStripsArmorAroundBallisticHitsOnly() {
        ShipAPI ship = shipWithDynamicValue(DisintegrationListener.BALLISTIC_ARMOR_DAMAGE_PERCENT_KEY, 50f);
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI target = armoredTarget(grid, point, 1);
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(300f);
        DisintegrationListener listener = new DisintegrationListener(ship);

        listener.modifyDamageDealt(projectileFrom(WeaponAPI.WeaponType.ENERGY), target, damage, point, false);
        verify(grid, never()).setArmorValue(anyInt(), anyInt(), anyFloat());

        listener.modifyDamageDealt(projectileFrom(WeaponAPI.WeaponType.BALLISTIC), target, damage, point, false);
        decay(target).advance(DisintegrationListener.STRIP_SECONDS);
        verify(grid).setArmorValue(2, 2, 90f);
    }
}
