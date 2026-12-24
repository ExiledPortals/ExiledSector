package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.awt.Color;

public final class WeaponSpecEdit {

    static final float INSTANT_BEAM_SPEED = 1_000_000f;
    static final float MIN_ORDNANCE_POINT_COST = 1f;
    static final float HOMING_TURN_RATE = 40f;
    static final float HOMING_TURN_ACCELERATION = 150f;

    private final WeaponSpecAPI spec;
    private final WeaponDerivedStats.Snapshot before;
    private MissileHull missileHull;
    private float missileManeuverabilityMult = 1f;

    WeaponSpecEdit(WeaponSpecAPI spec) {
        this.spec = spec;
        this.before = WeaponDerivedStats.snapshot(spec);
    }

    public WeaponSpecAPI spec() {
        return spec;
    }

    static float raised(float value, float percent) {
        return value * (1f + percent / 100f);
    }

    static float lowered(float value, float percent) {
        return value * Math.max(0f, 1f - percent / 100f);
    }

    static float sooner(float seconds, float percent) {
        return seconds / (1f + percent / 100f);
    }

    public void scaleDamage(float mult) {
        DamageAPI projectileDamage = projectileDamage();
        if (projectileDamage != null) {
            projectileDamage.setDamage(projectileDamage.getDamage() * mult);
        }
        if (spec instanceof BeamWeaponSpecAPI beam) {
            beam.setDamagePerSecond(beam.getDamagePerSecond() * mult);
        }
    }

    public void raiseRateOfFire(float percent) {
        if (spec instanceof ProjectileWeaponSpecAPI projectileWeapon) {
            projectileWeapon.setRefireDelay(sooner(projectileWeapon.getRefireDelay(), percent));
            projectileWeapon.setBurstDelay(sooner(projectileWeapon.getBurstDelay(), percent));
        }
        if (spec instanceof BeamWeaponSpecAPI beam && beam.isBurstBeam()) {
            beam.setBurstCooldown(sooner(beam.getBurstCooldown(), percent));
        }
    }

    public void cutRecoil(float percent) {
        spec.setMaxSpread(lowered(spec.getMaxSpread(), percent));
        spec.setMinSpread(lowered(spec.getMinSpread(), percent));
        spec.setSpreadBuildup(lowered(spec.getSpreadBuildup(), percent));
    }

    public void setRange(float range) {
        float oldRange = spec.getMaxRange();
        float newRange = Math.max(0f, range);
        if (oldRange <= 0f || newRange == oldRange) {
            return;
        }
        Object projectileSpec = spec.getProjectileSpec();
        float projectileRange = projectileSpec instanceof ProjectileSpecAPI projectile ? projectile.getMaxRange() : 0f;
        spec.setMaxRange(newRange);
        if (projectileSpec instanceof ProjectileSpecAPI projectile && projectileRange > 0f) {
            projectile.setMaxRange(projectileRange * newRange / oldRange);
        }
        if (projectileSpec instanceof MissileSpecAPI missile && missile.getMaxFlightTime() > 0f) {
            missile.setMaxFlightTime(missile.getMaxFlightTime() * newRange / oldRange);
        }
    }

    public void convertDamageTo(DamageType type) {
        spec.setDamageType(type);
        DamageAPI projectileDamage = projectileDamage();
        if (projectileDamage != null) {
            projectileDamage.setType(type);
        }
    }

    public void scaleFluxCost(float mult) {
        if (spec instanceof ProjectileWeaponSpecAPI projectileWeapon) {
            projectileWeapon.setEnergyPerShot(projectileWeapon.getEnergyPerShot() * mult);
            projectileWeapon.setEnergyPerSecond(projectileWeapon.getEnergyPerSecond() * mult);
        }
        if (spec instanceof BeamWeaponSpecAPI beam) {
            beam.setEnergyPerSecond(beam.getEnergyPerSecond() * mult);
        }
    }

    public void lowerOrdnancePointCost(float points) {
        float baseCost = spec.getOrdnancePointCost(null);
        spec.setOrdnancePointCost(Math.min(baseCost, Math.max(MIN_ORDNANCE_POINT_COST, baseCost - points)));
    }

    public void raiseProjectileSpeed(float percent) {
        if (!(spec instanceof ProjectileWeaponSpecAPI projectileWeapon)) {
            return;
        }
        float weaponSpeed = projectileWeapon.getProjectileSpeed(null, null);
        Object projectileSpec = spec.getProjectileSpec();
        float projectileSpeed = projectileSpec instanceof ProjectileSpecAPI projectile ? projectile.getMoveSpeed(null, null) : 0f;
        projectileWeapon.setProjectileSpeed(raised(weaponSpeed, percent));
        if (projectileSpec instanceof ProjectileSpecAPI projectile && projectileSpeed > 0f) {
            projectile.setMoveSpeed(raised(projectileSpeed, percent));
        }
    }

    public void addAiHint(AIHints hint) {
        spec.getAIHints().add(hint);
    }

    public void speedUpChargeUp(float percent) {
        if (spec instanceof ProjectileWeaponSpecAPI projectileWeapon) {
            projectileWeapon.setChargeTime(sooner(projectileWeapon.getChargeTime(), percent));
        }
        if (spec instanceof BeamWeaponSpecAPI beam) {
            beam.setChargeupTime(sooner(beam.getChargeupTime(), percent));
        }
    }

    public void makeBeamInstant() {
        if (spec instanceof BeamWeaponSpecAPI beam) {
            beam.setBeamSpeed(INSTANT_BEAM_SPEED);
        }
    }

    public void recolourBeam(Color fringe, Color core, Color glow) {
        if (spec instanceof BeamWeaponSpecAPI beam) {
            beam.setFringeColor(fringe);
            beam.setCoreColor(core);
            beam.setGlowColor(glow);
        }
    }

    public void recolourProjectile(Color fringe, Color core) {
        if (spec.getProjectileSpec() instanceof ProjectileSpecAPI projectile) {
            projectile.setFringeColor(fringe);
            projectile.setCoreColor(core);
        }
    }

    public void raiseMissileSpeed(float percent) {
        ShipHullSpecAPI.EngineSpecAPI engine = missileEngine();
        if (engine != null) {
            engine.setMaxSpeed(raised(engine.getMaxSpeed(), percent));
            engine.setAcceleration(raised(engine.getAcceleration(), percent));
        }
    }

    public void raiseMissileManeuverability(float percent) {
        missileManeuverabilityMult = raised(missileManeuverabilityMult, percent);
        ShipHullSpecAPI.EngineSpecAPI engine = missileEngine();
        if (engine != null) {
            engine.setMaxTurnRate(raised(engine.getMaxTurnRate(), percent));
            engine.setTurnAcceleration(raised(engine.getTurnAcceleration(), percent));
        }
    }

    public void lowerMissileTopSpeed(float percent) {
        float speedMult = lowered(1f, percent);
        ShipHullSpecAPI.EngineSpecAPI engine = missileEngine();
        if (speedMult <= 0f || engine == null || !(spec.getProjectileSpec() instanceof MissileSpecAPI missile)) {
            return;
        }
        engine.setMaxSpeed(engine.getMaxSpeed() * speedMult);
        missile.setMaxFlightTime(missile.getMaxFlightTime() / speedMult);
    }

    public void makeMissilesHome(String trackingText) {
        ShipHullSpecAPI.EngineSpecAPI engine = missileEngine();
        if (engine == null || !(spec.getProjectileSpec() instanceof MissileSpecAPI missile) || !MissileGuidance.guide(missile)) {
            return;
        }
        engine.setMaxTurnRate(Math.max(engine.getMaxTurnRate(), HOMING_TURN_RATE * missileManeuverabilityMult));
        engine.setTurnAcceleration(Math.max(engine.getTurnAcceleration(), HOMING_TURN_ACCELERATION * missileManeuverabilityMult));
        spec.setTrackingStr(trackingText);
    }

    public void raiseMissileHitpoints(float percent) {
        MissileHull hull = missileHull();
        if (hull != null) {
            hull.setHitpoints(raised(hull.spec().getHitpoints(), percent));
        }
    }

    void finish() {
        WeaponDerivedStats.refresh(spec, before);
    }

    private DamageAPI projectileDamage() {
        Object projectileSpec = spec.getProjectileSpec();
        if (projectileSpec instanceof MissileSpecAPI missile) {
            return missile.getDamage();
        }
        return projectileSpec instanceof ProjectileSpecAPI projectile ? projectile.getDamage() : null;
    }

    private ShipHullSpecAPI.EngineSpecAPI missileEngine() {
        MissileHull hull = missileHull();
        return hull == null ? null : hull.spec().getEngineSpec();
    }

    private MissileHull missileHull() {
        if (missileHull == null && spec.getProjectileSpec() instanceof MissileSpecAPI missile) {
            missileHull = MissileHull.privateCopyFor(missile);
        }
        return missileHull;
    }
}
