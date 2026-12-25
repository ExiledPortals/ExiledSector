package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.combat.LiveCombat;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.EmpOnlyHits;
import exiledsector.skills.skilleffect.FluxMoves;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

final class CriticalHitListener extends ShipCombatListener implements DamageDealtModifier {

    static final String HARD_FLUX_VENT_PERCENT_KEY = "exiledSector_criticalStrikeHardFluxVentPercent";
    static final String AMMO_RELOAD_KEY = "exiledSector_criticalStrikeAmmoReload";

    private final Random random;
    private final DoubleSupplier clock;
    private final BeamCrits beamCrits;
    private final Map<WeaponAPI, Float> lastReloadSeconds = new HashMap<>();
    private final KillChainBroadcast killChain;
    private final Supplier<CriticalHitStrength> hitStrengthSource;
    private final LateEmp lateEmp;
    private CriticalHitStrength hitStrength;

    @FunctionalInterface
    interface LateEmp {
        void queue(ShipAPI dealer, ShipAPI target, Vector2f point, float emp);
    }

    CriticalHitListener(ShipAPI ownerShip) {
        this(ownerShip, new Random(), LiveCombat::elapsedSeconds, CriticalHitStrength::inCombat);
    }

    CriticalHitListener(ShipAPI ownerShip, Random random, DoubleSupplier clock, Supplier<CriticalHitStrength> hitStrengthSource) {
        this(ownerShip, random, clock, hitStrengthSource, EmpOnlyHits::queue);
    }

    CriticalHitListener(ShipAPI ownerShip, Random random, DoubleSupplier clock, Supplier<CriticalHitStrength> hitStrengthSource, LateEmp lateEmp) {
        this(ownerShip, random, clock, hitStrengthSource, lateEmp, new KillChainBroadcast(clock));
    }

    CriticalHitListener(ShipAPI ownerShip, Random random, DoubleSupplier clock, Supplier<CriticalHitStrength> hitStrengthSource, LateEmp lateEmp,
                        KillChainBroadcast killChain) {
        super(ownerShip, "exiledSector_criticalHit_");
        this.random = random;
        this.clock = clock;
        this.beamCrits = new BeamCrits(random, clock);
        this.hitStrengthSource = hitStrengthSource;
        this.lateEmp = lateEmp;
        this.killChain = killChain;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        MutableShipStatsAPI dealerStats = damage.getStats();
        if (hitStrength != null && dealerStats != null) {
            hitStrength.release(dealerStats);
        }
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || dealerStats == null) {
            return null;
        }
        MutableShipStatsAPI critStats = ownerShip.getMutableStats();
        MutableShipStatsAPI chanceAndMultiplierStats = CriticalHits.chanceAndMultiplierStats(ownerShip);
        MutableShipStatsAPI carrierStats = CriticalHits.addedCarrierStats(ownerShip);
        float critShare = critShare(param, weapon, CriticalHits.chancePercent(chanceAndMultiplierStats, carrierStats, weapon, target),
                CriticalHits.hasLuckyChance(chanceAndMultiplierStats, carrierStats));
        if (critShare <= 0f) {
            return null;
        }
        reloadFiringWeapon(param, weapon);
        float hitDamage = CombatQueries.hitDamage(damage);
        if (!shieldHit) {
            queueEmp(target, point, hitDamage * critShare * CriticalHits.empSharePercent(critStats, weapon) / 100f);
        }
        if (CriticalHits.dealsNoExtraDamage(critStats)) {
            onCriticalStrike(0f);
            return null;
        }
        float damageBonusPercent = CriticalHits.damageBonusPercent(chanceAndMultiplierStats, carrierStats, weapon) * CriticalHits.extraDamageTakenMult(target, shieldHit);
        float damageMult = 1f + critShare * damageBonusPercent / 100f;
        if (damageMult == 1f) {
            return null;
        }
        damage.getModifier().modifyMult(modId, damageMult);
        if (!shieldHit && holdsHitStrength()) {
            hitStrength.hold(dealerStats, target, damageMult);
        }
        onCriticalStrike(hitDamage * (damageMult - 1f));
        launchSplinter(param, weapon, target, damageBonusPercent);
        return modId;
    }

    private void reloadFiringWeapon(Object param, WeaponAPI weapon) {
        int rounds = Math.round(magnitude(AMMO_RELOAD_KEY));
        if (rounds <= 0 || !weapon.usesAmmo() || weapon.getType() == WeaponAPI.WeaponType.MISSILE) {
            return;
        }
        if (param instanceof BeamAPI ? !beamCrits.claimReload(weapon) : !claimProjectileReload(weapon)) {
            return;
        }
        int maxAmmo = weapon.getMaxAmmo();
        int ammo = weapon.getAmmo();
        if (ammo < maxAmmo) {
            weapon.setAmmo(Math.min(maxAmmo, ammo + rounds));
        }
    }

    private boolean claimProjectileReload(WeaponAPI weapon) {
        float now = (float) clock.getAsDouble();
        Float lastReload = lastReloadSeconds.get(weapon);
        if (lastReload != null && now < lastReload + refireSeconds(weapon)) {
            return false;
        }
        lastReloadSeconds.put(weapon, now);
        return true;
    }

    static float refireSeconds(WeaponAPI weapon) {
        WeaponSpecAPI spec = weapon.getSpec();
        float burstSeconds = spec != null && spec.getBurstSize() > 1 ? spec.getBurstDuration() : 0f;
        return Math.max(0f, weapon.getCooldown()) + Math.max(0f, burstSeconds);
    }

    private void launchSplinter(Object param, WeaponAPI weapon, CombatEntityAPI target, float damageBonusPercent) {
        if (!CriticalHits.launchesUnstableFragment(ownerShip.getMutableStats()) || !(target instanceof ShipAPI targetShip)
                || !CombatQueries.isAliveNotHulk(targetShip) || !CombatQueries.isHostile(ownerShip, targetShip)) {
            return;
        }
        if (param instanceof BeamAPI && !beamCrits.claimSplinter(weapon)) {
            return;
        }
        SplinterFragments.launch(ownerShip, weapon, targetShip, SplinterFragments.damage(weapon.getDamage().getBaseDamage(), damageBonusPercent));
    }

    private void onCriticalStrike(float extraDamage) {
        float ventPercent = magnitude(HARD_FLUX_VENT_PERCENT_KEY);
        if (ventPercent > 0f && extraDamage > 0f) {
            FluxMoves.ventHardFlux(ownerShip.getFluxTracker(), extraDamage * ventPercent / 100f);
        }
        float allyRateOfFirePercent = magnitude(KillChainBroadcast.RATE_OF_FIRE_PERCENT_KEY);
        if (allyRateOfFirePercent > 0f) {
            killChain.broadcast(ownerShip, allyRateOfFirePercent);
        }
    }

    private void queueEmp(CombatEntityAPI target, Vector2f point, float emp) {
        if (emp > 0f && point != null && target instanceof ShipAPI targetShip) {
            lateEmp.queue(ownerShip, targetShip, point, emp);
        }
    }

    private float critShare(Object param, WeaponAPI weapon, float chancePercent, boolean lucky) {
        if (param instanceof BeamAPI beam) {
            return beamCrits.critShare(beam, weapon, chancePercent, lucky);
        }
        return CriticalHits.rollsCritical(random, chancePercent, lucky) ? 1f : 0f;
    }

    private boolean holdsHitStrength() {
        if (hitStrength == null) {
            hitStrength = hitStrengthSource.get();
        }
        return hitStrength != null;
    }
}
