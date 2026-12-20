package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import org.junit.jupiter.api.Test;

import static exiledsector.items.weapon.FakeWeaponSpecs.beam;
import static exiledsector.items.weapon.FakeWeaponSpecs.derived;
import static exiledsector.items.weapon.FakeWeaponSpecs.gun;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponSpecEditTest {

    private static final float TOLERANCE = 0.001f;

    private static void apply(WeaponSpecAPI spec, UnlockedWeaponModifier modifier, float value) {
        WeaponSpecEdit edit = new WeaponSpecEdit(spec);
        modifier.applyTo(edit, value);
        edit.finish();
    }

    private static ProjectileWeaponSpecAPI standardGun(FakeWeaponSpecs.Derived derived) {
        return gun(100f, 1f, 50f, derived);
    }

    private static float shotDamage(WeaponSpecAPI spec) {
        return ((ProjectileSpecAPI) spec.getProjectileSpec()).getDamage().getDamage();
    }

    @Test
    void increasedDamageRaisesTheShotAndItsDpsAndCutsFluxPerDamage() {
        FakeWeaponSpecs.Derived derived = derived(100f, 100f, 0.5f, 1f);
        ProjectileWeaponSpecAPI spec = standardGun(derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_PERCENT, 50f);

        assertEquals(150f, shotDamage(spec), TOLERANCE);
        assertEquals(150f, derived.dps, TOLERANCE);
        assertEquals(150f, derived.damagePerShot, TOLERANCE);
        assertEquals(50f / 150f, derived.fluxPerDam, TOLERANCE);
    }

    @Test
    void increasedRateOfFireShortensTheRefireDelayAndRaisesDps() {
        FakeWeaponSpecs.Derived derived = derived(100f, 100f, 0.5f, 1f);
        ProjectileWeaponSpecAPI spec = standardGun(derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RATE_OF_FIRE_PERCENT, 25f);

        assertEquals(0.8f, spec.getRefireDelay(), TOLERANCE);
        assertEquals(125f, derived.dps, TOLERANCE);
        assertEquals(1.25f, derived.rof, TOLERANCE);
        assertEquals(0.5f, derived.fluxPerDam, TOLERANCE);
    }

    @Test
    void lessFluxCostCutsEnergyPerShotAndFluxPerDamage() {
        FakeWeaponSpecs.Derived derived = derived(100f, 100f, 0.5f, 1f);
        ProjectileWeaponSpecAPI spec = standardGun(derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_FLUX_COST_PERCENT, 10f);

        assertEquals(45f, spec.getEnergyPerShot(), TOLERANCE);
        assertEquals(0.45f, derived.fluxPerDam, TOLERANCE);
        assertEquals(100f, derived.dps, TOLERANCE);
    }

    @Test
    void beamDamageAndFluxMoveTheBeamsDerivedStats() {
        FakeWeaponSpecs.Derived derived = derived(200f, 0f, 0.5f, 0f);
        BeamWeaponSpecAPI spec = beam(200f, 100f, derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_PERCENT, 10f);
        assertEquals(220f, spec.getDamagePerSecond(), TOLERANCE);
        assertEquals(220f, derived.dps, TOLERANCE);
        assertEquals(100f / 220f, derived.fluxPerDam, TOLERANCE);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_HELIX_BEAM, 60f);
        assertEquals(88f, spec.getDamagePerSecond(), TOLERANCE);
    }

    @Test
    void rangeEditsMoveTheWeaponAndItsProjectileTogether() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RANGE_PERCENT, 10f);
        assertEquals(660f, spec.getMaxRange(), TOLERANCE);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RANGE_FLAT, 40f);
        assertEquals(700f, spec.getMaxRange(), TOLERANCE);
        assertEquals(700f, ((ProjectileSpecAPI) spec.getProjectileSpec()).getMaxRange(), TOLERANCE);
    }

    @Test
    void handlingAndCostLinesEditTheirOwnSpecValues() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RECOIL_PERCENT, 20f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_ORDNANCE_POINT_COST_FLAT, 2f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_PROJECTILE_SPEED_PERCENT, 10f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_AMMO_CAPACITY_PERCENT, 10f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_AMMO_REGENERATION_PERCENT, 20f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_ALSO_TARGETS_MISSILES_AND_FIGHTERS, 1f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_POINT_DEFENSE_TARGETING, 1f);

        assertEquals(8f, spec.getMaxSpread(), TOLERANCE);
        assertEquals(3.2f, spec.getSpreadBuildup(), TOLERANCE);
        assertEquals(8f, spec.getOrdnancePointCost(null), TOLERANCE);
        assertEquals(880f, spec.getProjectileSpeed(null, null), TOLERANCE);
        assertEquals(880f, ((ProjectileSpecAPI) spec.getProjectileSpec()).getMoveSpeed(null, null), TOLERANCE);
        assertEquals(22, spec.getMaxAmmo());
        assertEquals(0.6f, spec.getAmmoPerSecond(), TOLERANCE);
        assertTrue(spec.getAIHints().contains(AIHints.PD_ALSO));
        assertTrue(spec.getAIHints().contains(AIHints.IGNORES_FLARES));
    }

    @Test
    void fasterChargeUpDividesTheChargeTime() {
        FakeWeaponSpecs.Derived derived = derived(200f, 0f, 0.5f, 0f);
        BeamWeaponSpecAPI spec = beam(200f, 100f, derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_CHARGE_UP_PERCENT, 25f);

        assertEquals(0.4f, spec.getChargeupTime(), TOLERANCE);
    }

    @Test
    void aFullConversionRetypesTheWeaponAndItsShots() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT, 100f);

        assertEquals(DamageType.FRAGMENTATION, spec.getDamageType());
        assertEquals(DamageType.FRAGMENTATION, ((ProjectileSpecAPI) spec.getProjectileSpec()).getDamage().getType());
    }

    @Test
    void theSplitTargetsLineMakesTheBeamInstant() {
        BeamWeaponSpecAPI spec = beam(200f, 100f, derived(200f, 0f, 0.5f, 0f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_SPLIT_TARGETS_FLAT, 1f);

        assertEquals(WeaponSpecEdit.INSTANT_BEAM_SPEED, spec.getBeamSpeed(), TOLERANCE);
    }
}
