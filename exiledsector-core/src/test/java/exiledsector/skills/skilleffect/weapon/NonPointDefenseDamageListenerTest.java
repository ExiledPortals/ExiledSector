package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NonPointDefenseDamageListenerTest {

    private static NonPointDefenseDamageListener listener(float percent) {
        ShipAPI owner = CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).id("escort")
                .dynamic(NonPointDefenseDamageListener.DAMAGE_PERCENT_KEY, percent)
                .build();
        return new NonPointDefenseDamageListener(owner);
    }

    private static WeaponAPI weapon(AIHints hint) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        if (hint != null) {
            when(weapon.hasAIHint(hint)).thenReturn(true);
        }
        return weapon;
    }

    private static DamagingProjectileAPI shotFrom(WeaponAPI weapon) {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        when(projectile.getWeapon()).thenReturn(weapon);
        return projectile;
    }

    @Test
    void offensiveWeaponHitsTakeTheReduction() {
        DamageAPI hit = damage();

        String modId = listener(-12f).modifyDamageDealt(shotFrom(weapon(null)), null, hit, new Vector2f(), false);

        assertEquals("exiledSector_nonPointDefenseDamage_escort", modId);
        verify(hit.getModifier()).modifyPercent(modId, -12f);
    }

    @Test
    void offensiveBeamsTakeTheReduction() {
        DamageAPI hit = damage();
        BeamAPI beam = mock(BeamAPI.class);
        WeaponAPI weapon = weapon(AIHints.PD_ALSO);
        when(beam.getWeapon()).thenReturn(weapon);

        String modId = listener(-12f).modifyDamageDealt(beam, null, hit, new Vector2f(), false);

        verify(hit.getModifier()).modifyPercent(modId, -12f);
    }

    @Test
    void pointDefenseWeaponsAreLeftAlone() {
        DamageAPI hit = damage();

        assertNull(listener(-12f).modifyDamageDealt(shotFrom(weapon(AIHints.PD)), null, hit, new Vector2f(), false));
        assertNull(listener(-12f).modifyDamageDealt(shotFrom(weapon(AIHints.PD_ONLY)), null, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void hitsWithoutAWeaponAndShipsWithoutTheEffectAreLeftAlone() {
        DamageAPI hit = damage();

        assertNull(listener(-12f).modifyDamageDealt(shotFrom(null), null, hit, new Vector2f(), false));
        assertNull(listener(-12f).modifyDamageDealt(null, null, hit, new Vector2f(), false));
        assertNull(listener(0f).modifyDamageDealt(shotFrom(weapon(null)), null, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }
}
