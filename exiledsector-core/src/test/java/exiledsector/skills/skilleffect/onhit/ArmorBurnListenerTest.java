package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.onhit.ArmorDecayTargets.armoredTarget;
import static exiledsector.skills.skilleffect.onhit.ArmorDecayTargets.decay;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ArmorBurnListenerTest {

    private static ShipAPI burningShip() {
        return TestShip.ship().dynamic(ArmorBurnListener.BURN_PERCENT_KEY, 5f).owner(0).build();
    }

    private static DamagingProjectileAPI shot() {
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(mock(WeaponAPI.class));
        return shot;
    }

    private static DamageAPI damage(float amount) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(amount);
        return damage;
    }

    @Test
    void aWeaponHitBurnsOnlyTheStruckCellOverThreeSecondsAndBurnsAddUp() {
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI enemy = armoredTarget(grid, point, 1);
        ArmorBurnListener listener = new ArmorBurnListener(burningShip());

        assertNull(listener.modifyDamageDealt(shot(), enemy, damage(300f), point, false));
        ArmorDecay armorDecay = decay(enemy);
        listener.modifyDamageDealt(shot(), enemy, damage(300f), point, false);

        armorDecay.advance(ArmorBurnListener.BURN_SECONDS / 3f);
        verify(grid).setArmorValue(2, 2, 90f);
        verify(grid, never()).setArmorValue(eq(1), eq(2), anyFloat());
    }

    @Test
    void shieldHitsAlliesAndHitsWithoutAWeaponNeverBurn() {
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI enemy = armoredTarget(grid, point, 1);
        ShipAPI ally = armoredTarget(grid, point, 0);
        ArmorBurnListener listener = new ArmorBurnListener(burningShip());

        listener.modifyDamageDealt(shot(), enemy, damage(300f), point, true);
        listener.modifyDamageDealt(shot(), ally, damage(300f), point, false);
        listener.modifyDamageDealt(mock(ShipAPI.class), enemy, damage(300f), point, false);

        verify(enemy, never()).addListener(any());
        verify(ally, never()).addListener(any());
    }

    @Test
    void aBurnGrantedToOneWeaponBurnsOnlyThatWeaponsHits() {
        Vector2f point = new Vector2f();
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        ShipAPI enemy = armoredTarget(grid, point, 1);
        ShipAPI ownerShip = TestShip.ship().owner(0).build();
        WeaponLocalMagnitudes.add(ownerShip, "burning_gun", ArmorBurnListener.BURN_PERCENT_KEY, 5f);
        ArmorBurnListener listener = new ArmorBurnListener(ownerShip);

        listener.modifyDamageDealt(shotFrom("plain_gun"), enemy, damage(300f), point, false);
        verify(enemy, never()).addListener(any());
        listener.modifyDamageDealt(shotFrom("burning_gun"), enemy, damage(300f), point, false);

        decay(enemy).advance(ArmorBurnListener.BURN_SECONDS / 3f);
        verify(grid).setArmorValue(2, 2, 95f);
    }

    private static DamagingProjectileAPI shotFrom(String weaponId) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(weapon);
        return shot;
    }
}
