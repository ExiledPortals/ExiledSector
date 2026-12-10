package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.AmmoTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SuperconductingConduitsListenerTest {

    private static WeaponAPI weapon(WeaponType type, float ordnancePoints) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        when(spec.getType()).thenReturn(type);
        when(spec.getOrdnancePointCost(any(), any())).thenReturn(ordnancePoints);
        when(weapon.getSpec()).thenReturn(spec);
        when(weapon.getType()).thenReturn(type);
        return weapon;
    }

    private static ShipAPI ship(List<WeaponAPI> weapons) {
        ShipAPI ship = TestShip.withDynamic(SuperconductingConduitsListener.FIRE_RATE_PERCENT_KEY, 60f);
        when(ship.getAllWeapons()).thenReturn(weapons);
        return ship;
    }

    @Test
    void theBonusShrinksInProportionPastTheOrdnanceLimitDownToAThird() {
        assertEquals(1f, SuperconductingConduitsListener.bonusShare(10f, 10f), 1e-5f);
        assertEquals(0.5f, SuperconductingConduitsListener.bonusShare(20f, 10f), 1e-5f);
        assertEquals(1f / 3f, SuperconductingConduitsListener.bonusShare(30f, 10f), 1e-5f);
        assertEquals(1f / 3f, SuperconductingConduitsListener.bonusShare(90f, 10f), 1e-5f);
    }

    @Test
    void missileWeaponsCoolDownAndReloadFaster() {
        WeaponAPI missile = weapon(WeaponType.MISSILE, 10f);
        when(missile.getCooldownRemaining()).thenReturn(1f);
        AmmoTrackerAPI ammo = mock(AmmoTrackerAPI.class);
        when(ammo.getReloadProgress()).thenReturn(0.2f);
        when(ammo.getAmmoPerSecond()).thenReturn(0.5f);
        when(ammo.getReloadSize()).thenReturn(1f);
        when(missile.getAmmoTracker()).thenReturn(ammo);

        new SuperconductingConduitsListener(ship(List.of(missile))).advance(1f);

        verify(missile).setRemainingCooldownTo(eq(0.4f, 1e-5f));
        verify(ammo).setReloadProgress(eq(0.5f, 1e-5f));
    }

    @Test
    void theFasterReloadMultipliesTheShipsAmmoRegeneration() {
        WeaponAPI missile = weapon(WeaponType.MISSILE, 10f);
        AmmoTrackerAPI ammo = mock(AmmoTrackerAPI.class);
        when(ammo.getReloadProgress()).thenReturn(0.2f);
        when(ammo.getAmmoPerSecond()).thenReturn(0.5f);
        when(ammo.getReloadSize()).thenReturn(1f);
        when(missile.getAmmoTracker()).thenReturn(ammo);
        ShipAPI ship = ship(List.of(missile));
        ship.getMutableStats().getMissileAmmoRegenMult().modifyMult("test", 2f);
        when(missile.getShip()).thenReturn(ship);

        new SuperconductingConduitsListener(ship).advance(1f);

        verify(ammo).setReloadProgress(eq(0.8f, 1e-5f));
    }

    @Test
    void tooManyOrdnancePointsOfThemWeakenTheBonus() {
        WeaponAPI first = weapon(WeaponType.MISSILE, 10f);
        WeaponAPI second = weapon(WeaponType.SYNERGY, 10f);
        when(first.getCooldownRemaining()).thenReturn(1f);

        new SuperconductingConduitsListener(ship(List.of(first, second))).advance(1f);

        verify(first).setRemainingCooldownTo(eq(0.7f, 1e-5f));
    }

    @Test
    void otherWeaponsAreLeftAlone() {
        WeaponAPI ballistic = weapon(WeaponType.BALLISTIC, 10f);
        when(ballistic.getCooldownRemaining()).thenReturn(1f);

        new SuperconductingConduitsListener(ship(List.of(ballistic))).advance(1f);

        verify(ballistic, never()).setRemainingCooldownTo(anyFloat());
    }
}
