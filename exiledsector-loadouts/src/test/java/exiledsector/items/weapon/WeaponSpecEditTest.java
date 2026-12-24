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
    void increasedLinesThatJoinTheShipsIncreasesLeaveTheSpecAlone() {
        FakeWeaponSpecs.Derived derived = derived(100f, 100f, 0.5f, 1f);
        ProjectileWeaponSpecAPI spec = standardGun(derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_DAMAGE_PERCENT, 50f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RANGE_PERCENT, 10f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_AMMO_CAPACITY_PERCENT, 10f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_AMMO_REGENERATION_PERCENT, 20f);

        assertEquals(100f, shotDamage(spec), TOLERANCE);
        assertEquals(100f, derived.dps, TOLERANCE);
        assertEquals(600f, spec.getMaxRange(), TOLERANCE);
        assertEquals(20, spec.getMaxAmmo());
        assertEquals(0.5f, spec.getAmmoPerSecond(), TOLERANCE);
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

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_FLUX_COST_MULT, 10f);

        assertEquals(45f, spec.getEnergyPerShot(), TOLERANCE);
        assertEquals(0.45f, derived.fluxPerDam, TOLERANCE);
        assertEquals(100f, derived.dps, TOLERANCE);
    }

    @Test
    void lessBeamDamageMovesTheBeamsDerivedStats() {
        FakeWeaponSpecs.Derived derived = derived(200f, 0f, 0.5f, 0f);
        BeamWeaponSpecAPI spec = beam(200f, 100f, derived);

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_HELIX_BEAM, 60f);

        assertEquals(80f, spec.getDamagePerSecond(), TOLERANCE);
        assertEquals(80f, derived.dps, TOLERANCE);
    }

    @Test
    void flatRangeMovesTheWeaponAndItsProjectileTogether() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RANGE_FLAT, 40f);

        assertEquals(640f, spec.getMaxRange(), TOLERANCE);
        assertEquals(640f, ((ProjectileSpecAPI) spec.getProjectileSpec()).getMaxRange(), TOLERANCE);
    }

    @Test
    void handlingAndCostLinesEditTheirOwnSpecValues() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_RECOIL_MULT, 20f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_ORDNANCE_POINT_COST_FLAT, 2f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_PROJECTILE_SPEED_PERCENT, 10f);
        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_ALSO_TARGETS_MISSILES_AND_FIGHTERS, 1f);

        assertEquals(8f, spec.getMaxSpread(), TOLERANCE);
        assertEquals(3.2f, spec.getSpreadBuildup(), TOLERANCE);
        assertEquals(8f, spec.getOrdnancePointCost(null), TOLERANCE);
        assertEquals(880f, spec.getProjectileSpeed(null, null), TOLERANCE);
        assertEquals(880f, ((ProjectileSpecAPI) spec.getProjectileSpec()).getMoveSpeed(null, null), TOLERANCE);
        assertTrue(spec.getAIHints().contains(AIHints.PD_ALSO));
    }

    @Test
    void aLowerOrdnancePointCostNeverTakesAWeaponBelowOnePointOrRaisesOneAlreadyBelowIt() {
        ProjectileWeaponSpecAPI cheapGun = standardGun(derived(100f, 100f, 0.5f, 1f));
        cheapGun.setOrdnancePointCost(3f);
        ProjectileWeaponSpecAPI freeGun = standardGun(derived(100f, 100f, 0.5f, 1f));
        freeGun.setOrdnancePointCost(0f);

        apply(cheapGun, UnlockedWeaponModifier.UNLOCKED_WEAPON_ORDNANCE_POINT_COST_FLAT, 3f);
        apply(freeGun, UnlockedWeaponModifier.UNLOCKED_WEAPON_ORDNANCE_POINT_COST_FLAT, 3f);

        assertEquals(1f, cheapGun.getOrdnancePointCost(null), TOLERANCE);
        assertEquals(0f, freeGun.getOrdnancePointCost(null), TOLERANCE);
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

    @Test
    void theSolarExplosionsLineTurnsTheBeamGold() {
        BeamWeaponSpecAPI spec = beam(200f, 100f, derived(200f, 0f, 0.5f, 0f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_SOLAR_EXPLOSIONS_FLAT, 3f);

        assertEquals(SolarLanceListener.BEAM_FRINGE, spec.getFringeColor());
        assertEquals(SolarLanceListener.BEAM_CORE, spec.getCoreColor());
        assertEquals(SolarLanceListener.BEAM_GLOW, spec.getGlowColor());
    }

    @Test
    void theHullHitArcLineTintsTheShotsBlue() {
        ProjectileWeaponSpecAPI spec = standardGun(derived(100f, 100f, 0.5f, 1f));

        apply(spec, UnlockedWeaponModifier.UNLOCKED_WEAPON_HULL_HIT_ARC_CHANCE_PERCENT, 5f);

        ProjectileSpecAPI shot = (ProjectileSpecAPI) spec.getProjectileSpec();
        assertEquals(UnlockedWeaponArcListener.PROJECTILE_FRINGE, shot.getFringeColor());
        assertEquals(UnlockedWeaponArcListener.PROJECTILE_CORE, shot.getCoreColor());
    }
}
