package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HardlightFocusListenerTest {

    private static ShipAPI ship(float percentPerStep) {
        return TestShip.ship("lumen").dynamic(HardlightFocusListener.DAMAGE_PERCENT_PER_RANGE_KEY, percentPerStep).build();
    }

    private static WeaponAPI beam(WeaponSize size, float baseRange) {
        WeaponAPI weapon = mock(WeaponAPI.class, RETURNS_DEEP_STUBS);
        when(weapon.isBeam()).thenReturn(true);
        when(weapon.getSize()).thenReturn(size);
        when(weapon.getSlot()).thenReturn(mock(WeaponSlotAPI.class));
        when(weapon.getSpec().getMaxRange()).thenReturn(baseRange);
        return weapon;
    }

    @Test
    void beamsLoseTheirBaseRangeOverTheSizeCap() {
        ShipAPI ship = ship(15f);
        HardlightFocusListener listener = new HardlightFocusListener(ship);

        assertEquals(-300f, listener.getWeaponBaseRangeFlatMod(ship, beam(WeaponSize.SMALL, HardlightFocusListener.SMALL_RANGE_CAP + 300f)));
        assertEquals(-400f, listener.getWeaponBaseRangeFlatMod(ship, beam(WeaponSize.MEDIUM, HardlightFocusListener.MEDIUM_RANGE_CAP + 400f)));
        assertEquals(0f, listener.getWeaponBaseRangeFlatMod(ship, beam(WeaponSize.LARGE, HardlightFocusListener.LARGE_RANGE_CAP - 100f)));
    }

    @Test
    void nonBeamsUnmountedWeaponsAndShipsWithoutTheEffectKeepTheirRange() {
        ShipAPI ship = ship(15f);
        HardlightFocusListener listener = new HardlightFocusListener(ship);
        WeaponAPI projectile = beam(WeaponSize.SMALL, 800f);
        when(projectile.isBeam()).thenReturn(false);
        WeaponAPI unmounted = beam(WeaponSize.SMALL, 800f);
        when(unmounted.getSlot()).thenReturn(null);
        ShipAPI without = ship(0f);

        assertEquals(0f, listener.getWeaponBaseRangeFlatMod(ship, projectile));
        assertEquals(0f, listener.getWeaponBaseRangeFlatMod(ship, unmounted));
        assertEquals(0f, new HardlightFocusListener(without).getWeaponBaseRangeFlatMod(without, beam(WeaponSize.SMALL, 800f)));
    }

    @Test
    void damageRisesPerHundredRangeCutWithSmallerSharesForBiggerBeams() {
        float steps = 4f;
        float overTheCap = steps * HardlightFocusListener.RANGE_STEP;

        assertEquals(steps * 15f, HardlightFocusListener.damagePercent(beam(WeaponSize.SMALL, HardlightFocusListener.SMALL_RANGE_CAP + overTheCap), 15f), 1e-4f);
        assertEquals(steps * 15f * HardlightFocusListener.MEDIUM_DAMAGE_SHARE,
                HardlightFocusListener.damagePercent(beam(WeaponSize.MEDIUM, HardlightFocusListener.MEDIUM_RANGE_CAP + overTheCap), 15f), 1e-4f);
        assertEquals(steps * 15f * HardlightFocusListener.LARGE_DAMAGE_SHARE,
                HardlightFocusListener.damagePercent(beam(WeaponSize.LARGE, HardlightFocusListener.LARGE_RANGE_CAP + overTheCap), 15f), 1e-4f);
    }

    @Test
    void everyBeamDealsTheExtraDamageEvenWithoutASlot() {
        ShipAPI ship = ship(15f);
        HardlightFocusListener listener = new HardlightFocusListener(ship);
        WeaponAPI slotless = beam(WeaponSize.SMALL, HardlightFocusListener.SMALL_RANGE_CAP + 2f * HardlightFocusListener.RANGE_STEP);
        when(slotless.getSlot()).thenReturn(null);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(slotless);
        DamageAPI damage = mock(DamageAPI.class, RETURNS_DEEP_STUBS);

        assertNull(listener.modifyDamageDealt(new Object(), null, damage, null, false));
        assertEquals("exiledSector_hardlightFocus_lumen", listener.modifyDamageDealt(beam, null, damage, null, false));
        verify(damage.getModifier()).modifyMult(org.mockito.ArgumentMatchers.eq("exiledSector_hardlightFocus_lumen"), eq(1f + 2f * 15f / 100f, 1e-5f));
    }
}
