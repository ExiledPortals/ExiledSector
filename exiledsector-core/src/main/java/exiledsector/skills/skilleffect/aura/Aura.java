package exiledsector.skills.skilleffect.aura;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public enum Aura {

    AUXILIARY_SCREEN("auxiliary_screen", Reservation.RESERVES, AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT),
    DMOD("dmod", Reservation.RESERVES, AuraSkillEffect.ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD, AuraSkillEffect.ALLY_TOP_SPEED_PERCENT_PER_DMOD),
    REPAIR_COORDINATOR("repair_coordinator", Reservation.RESERVES, AuraSkillEffect.REPAIR_COORDINATOR_ARMOR_PERCENT),
    HARMONIC_TUNING("harmonic_tuning", Reservation.RESERVES, AuraSkillEffect.ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT),
    TERRIFYING_PRESENCE("terrifying_presence", Reservation.RESERVES, AuraSkillEffect.TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT),
    RATE_OF_FIRE("rate_of_fire", Reservation.RESERVES, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT),
    DISABLED_ENEMY_DAMAGE("disabled_enemy_damage", Reservation.RESERVES, AuraSkillEffect.DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT),
    MALFUNCTION("malfunction", Reservation.RESERVES, AuraSkillEffect.MALFUNCTION_AURA_PERCENT),
    GRAVITY_DRAG("gravity_drag", Reservation.RESERVES, AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT,
            AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT),
    BALLISTIC_WEAPONS("ballistic_weapons", Reservation.RESERVES, AuraSkillEffect.AURA_BALLISTIC_WEAPON_DAMAGE_PERCENT,
            AuraSkillEffect.AURA_BALLISTIC_WEAPON_PROJECTILE_SPEED_PERCENT),
    BEAM_WEAPONS("beam_weapons", Reservation.RESERVES, AuraSkillEffect.AURA_BEAM_WEAPON_DAMAGE_PERCENT,
            AuraSkillEffect.AURA_BEAM_WEAPON_HARD_FLUX_PERCENT),
    NON_BEAM_ENERGY_WEAPONS("non_beam_energy_weapons", Reservation.RESERVES, AuraSkillEffect.AURA_NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED_PERCENT,
            AuraSkillEffect.AURA_NON_BEAM_ENERGY_WEAPON_RANGE_PERCENT),
    ENERGY_DAMAGE_TAKEN("energy_damage_taken", Reservation.RESERVES, AuraSkillEffect.AURA_ENERGY_DAMAGE_TAKEN_PERCENT),
    MISSILES("missiles", Reservation.RESERVES, AuraSkillEffect.AURA_MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT,
            AuraSkillEffect.AURA_MISSILE_WEAPON_HEALTH_PERCENT),
    DISCIPLINE("discipline", Reservation.RESERVES, AuraSkillEffect.AURA_FLUX_CAPACITY_PERCENT),
    ANGER("anger", Reservation.RESERVES, AuraSkillEffect.AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT),
    WRATH("wrath", Reservation.RESERVES, AuraSkillEffect.AURA_ADDED_KINETIC_DAMAGE_FLAT),
    HATRED("hatred", Reservation.RESERVES, AuraSkillEffect.AURA_EXTRA_FRAGMENTATION_DAMAGE_PERCENT),
    CLARITY("clarity", Reservation.RESERVES, AuraSkillEffect.AURA_FLUX_DISSIPATION_PERCENT),
    DETERMINATION("determination", Reservation.RESERVES, AuraSkillEffect.AURA_ARMOR_DAMAGE_TAKEN_PERCENT),
    VITALITY("vitality", Reservation.RESERVES, AuraSkillEffect.AURA_HULL_DAMAGE_TAKEN_PERCENT),
    HASTE("haste", Reservation.RESERVES, AuraSkillEffect.AURA_TOP_SPEED_PERCENT, AuraSkillEffect.AURA_MANEUVERABILITY_PERCENT),
    GRACE("grace", Reservation.RESERVES, AuraSkillEffect.AURA_PHASE_CLOAK_ACTIVATION_COST_PERCENT,
            AuraSkillEffect.AURA_PHASE_CLOAK_UPKEEP_COST_PERCENT),
    ENTROPY_PROJECTOR("entropy_projector", Reservation.HULL_MOD_EQUIVALENT, AuraSkillEffect.ENTROPY_PROJECTOR_ARCS_FLAT);

    public enum Reservation {
        RESERVES,
        HULL_MOD_EQUIVALENT
    }

    private static final Map<String, Aura> BY_ID = new HashMap<>();
    private static final Map<SkillEffect, Aura> BY_MAIN_EFFECT = new HashMap<>();

    static {
        for (Aura aura : values()) {
            BY_ID.put(aura.id, aura);
            aura.mainEffects.forEach(mainEffect -> BY_MAIN_EFFECT.put(mainEffect, aura));
        }
    }

    private final String id;
    private final Reservation reservation;
    private final List<SkillEffect> mainEffects;

    Aura(String id, Reservation reservation, SkillEffect... mainEffects) {
        this.id = id;
        this.reservation = reservation;
        this.mainEffects = List.of(mainEffects);
    }

    public boolean reserves() {
        return reservation == Reservation.RESERVES;
    }

    public String id() {
        return id;
    }

    public List<SkillEffect> mainEffects() {
        return mainEffects;
    }

    public static Aura byId(String id) {
        return BY_ID.get(id);
    }

    public static Aura withMainEffect(SkillEffect effect) {
        return BY_MAIN_EFFECT.get(effect);
    }

    public static DescribeContext presenceContext(List<SkillTypeEffect> effects) {
        return DescribeContext.of(effects.stream().filter(effect -> withMainEffect(effect.effect()) != null).toList(), null);
    }

    boolean isPresentIn(Map<SkillEffect, Float> magnitudes) {
        for (SkillEffect mainEffect : mainEffects) {
            Float magnitude = magnitudes.get(mainEffect);
            if (magnitude != null && magnitude != 0f) {
                return true;
            }
        }
        return false;
    }

    boolean reservationShownOn(SkillEffect effect, DescribeContext context) {
        if (!reserves() || !context.showsReservations()) {
            return false;
        }
        for (SkillEffect mainEffect : mainEffects) {
            if (mainEffect == effect) {
                return true;
            }
            if (context.magnitudeOf(mainEffect) != 0f) {
                return false;
            }
        }
        return false;
    }
}
