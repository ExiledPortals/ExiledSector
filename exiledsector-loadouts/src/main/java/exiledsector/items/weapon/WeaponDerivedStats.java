package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;

import java.lang.invoke.MethodHandles;

final class WeaponDerivedStats {

    static final float NO_BURST = -1f;
    static final float SUSTAINED_SECONDS = 30f;
    static final float BEAM_VALUE_AMMO = 1000f;
    static final float VALUE_DPS_WEIGHT = 0.1f;
    static final float VALUE_FLUX_WEIGHT = 0.02f;
    static final float VALUE_RANGE_WEIGHT = 0.002f;
    static final float VALUE_AMMO_CAP = 10f;
    static final float BEAM_WIND_SHARE = 0.333f;
    static final int LONG_BURST = 100;
    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(WeaponDerivedStats.class));

    record Snapshot(float projectileDamage, float damagePerShot, float empPerShot, float burstDamage, float sustainedDps,
                    float chargeTime, float energyPerSecond, float energyPerShot, float fluxPerDam, float ammoPerSecond) {
    }

    record Values(float dps, float sustainedDps, float emp, float burstDamage, float fluxPerDam, float rof, float damageOver30Sec,
                  float baseValue, float burstFireDuration, float damagePerShot, float empPerShot) {
    }

    private WeaponDerivedStats() {
    }

    static Snapshot snapshot(WeaponSpecAPI spec) {
        DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        if (derived == null) {
            return null;
        }
        ProjectileWeaponSpecAPI projectileWeapon = spec instanceof ProjectileWeaponSpecAPI projectile ? projectile : null;
        return new Snapshot(projectileDamage(spec), derived.getDamagePerShot(), derived.getEmpPerShot(), derived.getBurstDamage(),
                derived.getSustainedDps(), spec.getChargeTime(), projectileWeapon == null ? 0f : projectileWeapon.getEnergyPerSecond(),
                projectileWeapon == null ? 0f : projectileWeapon.getEnergyPerShot(), derived.getFluxPerDam(), spec.getAmmoPerSecond());
    }

    static void refresh(WeaponSpecAPI spec, Snapshot before) {
        DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        Values values = before == null || derived == null ? null : computed(spec, before);
        if (values != null) {
            write(derived, values);
        }
    }

    static Values computed(WeaponSpecAPI spec, Snapshot before) {
        if (spec instanceof BeamWeaponSpecAPI beam) {
            return beamValues(beam);
        }
        if (spec instanceof ProjectileWeaponSpecAPI projectileWeapon) {
            return projectileValues(projectileWeapon, before);
        }
        return null;
    }

    private static Values beamValues(BeamWeaponSpecAPI beam) {
        float dps;
        float sustainedDps;
        float emp;
        float burstDamage;
        float fluxPerDam;
        float rof = 0f;
        float burstFireDuration;
        if (beam.getBurstDuration() > 0f) {
            float windUp = beam.isBeamFireOnlyOnFullCharge() ? 0f : beam.getChargeupTime();
            float cycle = beam.getChargeupTime() + beam.getChargedownTime() + beam.getBurstDuration() + beam.getBurstCooldown();
            burstFireDuration = beam.getChargeupTime() + beam.getChargedownTime() + beam.getBurstDuration();
            burstDamage = beam.getDamagePerSecond() * ((windUp + beam.getChargedownTime()) * BEAM_WIND_SHARE + beam.getBurstDuration());
            dps = burstDamage / cycle;
            fluxPerDam = burstDamage <= 0f ? 0f : beam.getEnergyPerSecond() * (beam.getChargeupTime() + beam.getBurstDuration()) / burstDamage;
            emp = beam.getEMPPerSecond() * ((beam.getChargeupTime() + beam.getChargedownTime()) * BEAM_WIND_SHARE + beam.getBurstDuration()) / cycle;
            sustainedDps = beam.usesAmmo() && beam.getAmmoPerSecond() > 0f ? burstDamage * beam.getAmmoPerSecond() : dps;
            rof = 1f / cycle;
        } else {
            dps = beam.getDamagePerSecond();
            sustainedDps = dps;
            emp = beam.getEMPPerSecond();
            burstDamage = NO_BURST;
            burstFireDuration = beam.getChargedownTime();
            fluxPerDam = dps <= 0f ? 0f : beam.getEnergyPerSecond() / dps;
        }
        float damageOver30Sec = (dps + emp) * SUSTAINED_SECONDS;
        return new Values(dps, sustainedDps, emp, burstDamage, fluxPerDam, rof, damageOver30Sec,
                baseValue(dps, fluxPerDam, beam.getMaxRange(), BEAM_VALUE_AMMO), burstFireDuration, 0f, 0f);
    }

    private static Values projectileValues(ProjectileWeaponSpecAPI weapon, Snapshot before) {
        float damageRatio = before.projectileDamage() > 0f ? projectileDamage(weapon) / before.projectileDamage() : 1f;
        float damagePerShot = before.damagePerShot() * damageRatio;
        float empPerShot = before.empPerShot();
        int burstSize = weapon.getBurstSize();
        float cycle = weapon.getChargeTime() + weapon.getRefireDelay() + weapon.getBurstDelay() * Math.max(0, burstSize - 1);
        float dps = cycle <= 0f ? 0f : damagePerShot * Math.max(1, burstSize) / cycle;
        float emp = damagePerShot <= 0f ? 0f : dps * empPerShot / damagePerShot;
        float burstDamage = before.burstDamage() == NO_BURST ? NO_BURST : burstSize * damagePerShot;
        float burstFireDuration = burstSize <= 1 || burstSize > LONG_BURST ? weapon.getChargeTime()
                : weapon.getChargeTime() + weapon.getBurstDelay() * (burstSize - 1f);
        float sustainedDps = dps;
        if (weapon.usesAmmo() && weapon.getAmmoPerSecond() > 0f) {
            float regenRatio = before.ammoPerSecond() > 0f ? weapon.getAmmoPerSecond() / before.ammoPerSecond() : 1f;
            sustainedDps = before.sustainedDps() * damageRatio * regenRatio;
        }
        float fluxPerDam = fluxPerDamage(weapon, before, damagePerShot, burstSize);
        float rof = cycle <= 0f ? 0f : burstSize / cycle;
        float shotsLast = rof <= 0f ? 0f : weapon.getMaxAmmo() / rof;
        float damageOver30Sec = (dps + emp) * Math.min(shotsLast, SUSTAINED_SECONDS);
        return new Values(dps, sustainedDps, emp, burstDamage, fluxPerDam, rof, damageOver30Sec,
                baseValue(dps, fluxPerDam, weapon.getMaxRange(), weapon.getMaxAmmo()), burstFireDuration, damagePerShot, empPerShot);
    }

    private static float fluxPerDamage(ProjectileWeaponSpecAPI weapon, Snapshot before, float damagePerShot, int burstSize) {
        float oldFlux = before.fluxPerDam() * Math.max(1f, before.damagePerShot() * burstSize);
        float oldShotFlux = oldFlux - before.chargeTime() * before.energyPerSecond();
        float shotRatio = before.energyPerShot() > 0f ? weapon.getEnergyPerShot() / before.energyPerShot() : 1f;
        float newFlux = weapon.getChargeTime() * weapon.getEnergyPerSecond() + oldShotFlux * shotRatio;
        return newFlux / Math.max(1f, damagePerShot * burstSize);
    }

    private static float baseValue(float dps, float fluxPerDam, float range, float ammo) {
        return (dps * VALUE_DPS_WEIGHT - fluxPerDam * dps * VALUE_FLUX_WEIGHT) * range * VALUE_RANGE_WEIGHT
                * Math.min(ammo, VALUE_AMMO_CAP) / VALUE_AMMO_CAP;
    }

    static float projectileDamage(WeaponSpecAPI spec) {
        Object projectileSpec = spec.getProjectileSpec();
        DamageAPI damage = null;
        if (projectileSpec instanceof MissileSpecAPI missile) {
            damage = missile.getDamage();
        } else if (projectileSpec instanceof ProjectileSpecAPI projectile) {
            damage = projectile.getDamage();
        }
        return damage == null ? 0f : damage.getDamage();
    }

    // java:S3011: the derived stats have no setters; their public fields are what the game itself fills in at load
    @SuppressWarnings("java:S3011")
    private static void write(DerivedWeaponStatsAPI derived, Values values) {
        try {
            Class<?> statsClass = derived.getClass();
            setField(statsClass, derived, "dps", values.dps());
            setField(statsClass, derived, "sustainedDps", values.sustainedDps());
            setField(statsClass, derived, "emp", values.emp());
            setField(statsClass, derived, "burstDamage", values.burstDamage());
            setField(statsClass, derived, "fluxPerDam", values.fluxPerDam());
            setField(statsClass, derived, "rof", values.rof());
            setField(statsClass, derived, "damageOver30Sec", values.damageOver30Sec());
            setField(statsClass, derived, "baseValue", values.baseValue());
            setField(statsClass, derived, "burstFireDuration", values.burstFireDuration());
            if (values.damagePerShot() > 0f) {
                setField(statsClass, derived, "damagePerShot", values.damagePerShot());
                setField(statsClass, derived, "empPerShot", values.empPerShot());
            }
        } catch (Throwable e) {
            FAILURES.report("derivedStats", ExiledSector.LOG_PREFIX + "DRM-unlocked weapon tooltips show the base weapon's DPS and flux: "
                    + "the derived weapon stats could not be updated", e);
        }
    }

    private static void setField(Class<?> statsClass, Object derived, String fieldName, float value) throws Throwable {
        MethodHandles.publicLookup().findSetter(statsClass, fieldName, float.class).invoke(derived, value);
    }
}
