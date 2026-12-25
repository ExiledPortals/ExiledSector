package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.AmmoTrackerAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.floatThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnlockedWeaponIncreaseStageTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private final ShipAPI ownerShip = TestShip.ship().build();

    private WeaponAPI weapon(String weaponId, WeaponType type, boolean beam) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(weapon.getShip()).thenReturn(ownerShip);
        when(weapon.getType()).thenReturn(type);
        when(weapon.isBeam()).thenReturn(beam);
        return weapon;
    }

    @Test
    void increasedDamageJoinsTheShipsIncreasesForThatWeaponType() {
        ownerShip.getMutableStats().getBallisticWeaponDamageMult().modifyPercent("tree", 30f);
        WeaponAPI gun = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa", WeaponType.BALLISTIC, false);
        UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.DAMAGE_KEY).install(ownerShip, gun, 20f);
        UnlockedWeaponDamageListener listener = ownerShip.getListeners(UnlockedWeaponDamageListener.class).get(0);
        DamageAPI damage = mock(DamageAPI.class);
        MutableStat hitModifier = new MutableStat(1f);
        when(damage.getModifier()).thenReturn(hitModifier);

        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(gun);

        listener.modifyDamageDealt(shot, TestShip.ship().enemy().build(), damage, new Vector2f(), true);

        assertEquals(150f / 130f, hitModifier.getModifiedValue(), TOLERANCE);
    }

    @Test
    void aBeamCountsTheBeamAndEnergyIncreasesAsTheShipsShare() {
        ownerShip.getMutableStats().getEnergyWeaponDamageMult().modifyPercent("tree", 10f);
        ownerShip.getMutableStats().getBeamWeaponDamageMult().modifyPercent("tree", 15f);
        ownerShip.getMutableStats().getBallisticWeaponDamageMult().modifyPercent("tree", 50f);

        assertEquals(25f, WeaponIncreaseStage.damagePercent(ownerShip, weapon("lance", WeaponType.ENERGY, true)));
        assertEquals(1.2f, WeaponIncreaseStage.joinedMult(25f, 25f), TOLERANCE);
    }

    @Test
    void increasedRangeIsAPercentModOfThatWeaponOnly() {
        WeaponAPI gun = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa", WeaponType.BALLISTIC, false);
        WeaponAPI plainGun = weapon("lightmortar", WeaponType.BALLISTIC, false);

        UnlockedWeaponCombatLine.rangePercent().install(ownerShip, gun, 10f);
        UnlockedWeaponRangeListener listener = ownerShip.getListeners(UnlockedWeaponRangeListener.class).get(0);

        assertEquals(10f, listener.getWeaponRangePercentMod(ownerShip, gun));
        assertEquals(0f, listener.getWeaponRangePercentMod(ownerShip, plainGun));
        assertEquals(1f, listener.getWeaponRangeMultMod(ownerShip, gun));
        assertEquals(0f, listener.getWeaponRangeFlatMod(ownerShip, gun));
    }

    @Test
    void increasedAmmoCapacityAndRegenerationJoinTheShipsAmmoIncreases() {
        ownerShip.getMutableStats().getMissileAmmoBonus().modifyPercent("tree", 50f);
        ownerShip.getMutableStats().getMissileAmmoRegenMult().modifyPercent("tree", 100f);
        WeaponAPI launcher = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa", WeaponType.MISSILE, false);
        AmmoTrackerAPI tracker = mock(AmmoTrackerAPI.class);
        when(launcher.usesAmmo()).thenReturn(true);
        when(launcher.getMaxAmmo()).thenReturn(30);
        when(launcher.getAmmoTracker()).thenReturn(tracker);
        when(tracker.getAmmoPerSecond()).thenReturn(0.5f);

        UnlockedWeaponCombatLine.ammoCapacity().install(ownerShip, launcher, 30f);
        UnlockedWeaponCombatLine.ammoRegeneration().install(ownerShip, launcher, 20f);

        verify(launcher).setMaxAmmo(36);
        verify(launcher).resetAmmo();
        verify(tracker).setAmmoPerSecond(near(0.55f));
    }

    @Test
    void aWeaponWithoutAmmoKeepsItsAmmoUntouched() {
        WeaponAPI gun = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa", WeaponType.ENERGY, false);

        UnlockedWeaponCombatLine.ammoCapacity().install(ownerShip, gun, 30f);
        UnlockedWeaponCombatLine.ammoRegeneration().install(ownerShip, gun, 20f);

        verify(gun, never()).setMaxAmmo(anyInt());
        assertEquals(0f, WeaponLocalMagnitudes.of(ownerShip, gun, UnlockedWeaponDamageListener.DAMAGE_KEY));
    }

    private static float near(float value) {
        return floatThat(actual -> Math.abs(actual - value) <= TOLERANCE);
    }
}
