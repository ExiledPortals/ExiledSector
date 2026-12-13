package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.StatFloors;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.movement.Maneuverability;
import exiledsector.skills.skilleffect.onhit.BeamHardFluxListener;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

import static exiledsector.skills.skilleffect.StatTarget.all;
import static exiledsector.skills.skilleffect.StatTarget.liveBonus;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;
import static exiledsector.skills.skilleffect.StatTarget.scaled;

enum SharedStat {

    BALLISTIC_WEAPON_DAMAGE(WeaponStatFamily.DAMAGE.target(WeaponScope.BALLISTIC)),
    BALLISTIC_WEAPON_PROJECTILE_SPEED(WeaponStatFamily.PROJECTILE_SPEED.target(WeaponScope.BALLISTIC)),
    BEAM_WEAPON_DAMAGE(WeaponStatFamily.DAMAGE.target(WeaponScope.BEAM)),
    BEAM_WEAPON_HARD_FLUX(null) {
        @Override
        void apply(ShipAPI target, float percent) {
            BeamHardFluxListener.grant(target, modId(), percent);
        }

        @Override
        void remove(ShipAPI target) {
            BeamHardFluxListener.revoke(target, modId());
        }
    },
    NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED(WeaponStatFamily.PROJECTILE_SPEED.target(WeaponScope.NON_BEAM_ENERGY)),
    NON_BEAM_ENERGY_WEAPON_RANGE(WeaponStatFamily.RANGE.target(WeaponScope.NON_BEAM_ENERGY)),
    ENERGY_DAMAGE_TAKEN(scaled(all(liveStat(MutableShipStatsAPI::getEnergyDamageTakenMult),
            liveStat(MutableShipStatsAPI::getEnergyShieldDamageTakenMult)), -1f)),
    MISSILE_MANEUVERABILITY(WeaponStatFamily.FLIGHT_MANEUVERABILITY.target(WeaponScope.MISSILE)),
    MISSILE_HITPOINTS(WeaponStatFamily.HEALTH.target(WeaponScope.MISSILE)),
    FLUX_CAPACITY(liveStat(MutableShipStatsAPI::getFluxCapacity)),
    FLUX_DISSIPATION(liveStat(MutableShipStatsAPI::getFluxDissipation)),
    ARMOR_DAMAGE_TAKEN(scaled(liveStat(MutableShipStatsAPI::getArmorDamageTakenMult), -1f), StatMode.MULT),
    HULL_DAMAGE_TAKEN(scaled(liveStat(MutableShipStatsAPI::getHullDamageTakenMult), -1f), StatMode.MULT),
    TOP_SPEED(liveStat(MutableShipStatsAPI::getMaxSpeed)),
    MANEUVERABILITY(Maneuverability.target()),
    PHASE_CLOAK_ACTIVATION_COST(scaled(liveBonus(MutableShipStatsAPI::getPhaseCloakActivationCostBonus), -1f)),
    PHASE_CLOAK_UPKEEP_COST(scaled(liveBonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus), -1f)),
    ADDED_HIGH_EXPLOSIVE_DAMAGE(null) {
        @Override
        void apply(ShipAPI target, float damagePerSecond) {
            AuraHitDamageListener.grant(target, AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, modId(), damagePerSecond);
        }

        @Override
        void remove(ShipAPI target) {
            AuraHitDamageListener.revoke(target, AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, modId());
        }
    },
    ADDED_KINETIC_DAMAGE(null) {
        @Override
        void apply(ShipAPI target, float highDamagePerSecond) {
            AuraHitDamageListener.grant(target, AuraHitDamageListener.ADDED_KINETIC_KEY, modId(), highDamagePerSecond);
        }

        @Override
        void remove(ShipAPI target) {
            AuraHitDamageListener.revoke(target, AuraHitDamageListener.ADDED_KINETIC_KEY, modId());
        }
    },
    EXTRA_FRAGMENTATION_DAMAGE(null) {
        @Override
        void apply(ShipAPI target, float percent) {
            AuraHitDamageListener.grant(target, AuraHitDamageListener.EXTRA_FRAGMENTATION_PERCENT_KEY, modId(), percent);
        }

        @Override
        void remove(ShipAPI target) {
            AuraHitDamageListener.revoke(target, AuraHitDamageListener.EXTRA_FRAGMENTATION_PERCENT_KEY, modId());
        }
    };

    private static final String ID_PREFIX = "exiledSector_sharedStatAura_";

    private final StatTarget percentTarget;
    private final StatMode mode;

    SharedStat(StatTarget percentTarget) {
        this(percentTarget, StatMode.PERCENT);
    }

    SharedStat(StatTarget percentTarget, StatMode mode) {
        this.percentTarget = percentTarget;
        this.mode = mode;
    }

    String magnitudeKey() {
        return ID_PREFIX + name();
    }

    final String modId() {
        return ID_PREFIX + name();
    }

    void apply(ShipAPI target, float percent) {
        percentTarget.apply(target.getMutableStats(), modId(), mode(), percent);
        applyFloors(target);
    }

    void remove(ShipAPI target) {
        percentTarget.remove(target.getMutableStats(), modId());
        applyFloors(target);
    }

    StatMode mode() {
        return mode;
    }

    private void applyFloors(ShipAPI target) {
        if (this == PHASE_CLOAK_ACTIVATION_COST || this == PHASE_CLOAK_UPKEEP_COST) {
            StatFloors.floorPhaseCosts(target.getMutableStats());
        } else if (this == ENERGY_DAMAGE_TAKEN) {
            StatFloors.floorDamageTaken(target.getMutableStats());
        }
    }
}
