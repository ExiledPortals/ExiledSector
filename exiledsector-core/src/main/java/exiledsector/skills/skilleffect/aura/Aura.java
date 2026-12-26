package exiledsector.skills.skilleffect.aura;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.SkillEffect;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public enum Aura {

    AUXILIARY_SCREEN("auxiliary_screen", Affects.ALLIES, Reservation.RESERVES, new Color(120, 200, 255),
            AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT),
    DMOD("dmod", Affects.ALLIES, Reservation.RESERVES, new Color(200, 150, 95), AuraSkillEffect.ALLY_ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD,
            AuraSkillEffect.ALLY_TOP_SPEED_PERCENT_PER_DMOD),
    REPAIR_COORDINATOR("repair_coordinator", Affects.ALLIES, Reservation.RESERVES, new Color(255, 200, 120),
            AuraSkillEffect.REPAIR_COORDINATOR_ARMOR_PERCENT),
    HARMONIC_TUNING("harmonic_tuning", Affects.ALLIES, Reservation.RESERVES, new Color(205, 145, 255),
            AuraSkillEffect.ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT),
    TERRIFYING_PRESENCE("terrifying_presence", Affects.ENEMIES, Reservation.RESERVES, new Color(190, 35, 60),
            AuraSkillEffect.TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT),
    RATE_OF_FIRE("rate_of_fire", Affects.ENEMIES, Reservation.RESERVES, new Color(255, 135, 50), AuraSkillEffect.RATE_OF_FIRE_AURA_MULT),
    DISABLED_ENEMY_DAMAGE("disabled_enemy_damage", Affects.ENEMIES, Reservation.RESERVES, new Color(255, 85, 85),
            AuraSkillEffect.DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT),
    MALFUNCTION("malfunction", Affects.ENEMIES, Reservation.RESERVES, new Color(235, 220, 70), AuraSkillEffect.MALFUNCTION_AURA_PERCENT),
    GRAVITY_DRAG("gravity_drag", Affects.ENEMIES, Reservation.RESERVES, new Color(120, 80, 220), AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT,
            AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT),
    BALLISTIC_WEAPONS("ballistic_weapons", Affects.ALLIES, Reservation.RESERVES, new Color(255, 210, 90),
            AuraSkillEffect.AURA_BALLISTIC_WEAPON_DAMAGE_PERCENT, AuraSkillEffect.AURA_BALLISTIC_WEAPON_PROJECTILE_SPEED_PERCENT),
    BEAM_WEAPONS("beam_weapons", Affects.ALLIES, Reservation.RESERVES, new Color(110, 225, 255), AuraSkillEffect.AURA_BEAM_WEAPON_DAMAGE_PERCENT,
            AuraSkillEffect.AURA_BEAM_WEAPON_HARD_FLUX_PERCENT),
    NON_BEAM_ENERGY_WEAPONS("non_beam_energy_weapons", Affects.ALLIES, Reservation.RESERVES, new Color(70, 150, 255),
            AuraSkillEffect.AURA_NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED_PERCENT, AuraSkillEffect.AURA_NON_BEAM_ENERGY_WEAPON_RANGE_PERCENT),
    ENERGY_DAMAGE_TAKEN("energy_damage_taken", Affects.ALLIES, Reservation.RESERVES, new Color(160, 180, 255),
            AuraSkillEffect.AURA_ENERGY_DAMAGE_TAKEN_PERCENT),
    MISSILES("missiles", Affects.ALLIES, Reservation.RESERVES, new Color(170, 255, 90),
            AuraSkillEffect.AURA_MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT, AuraSkillEffect.AURA_MISSILE_WEAPON_HEALTH_PERCENT),
    DISCIPLINE("discipline", Affects.ALLIES, Reservation.RESERVES, new Color(60, 95, 255), AuraSkillEffect.AURA_FLUX_CAPACITY_PERCENT),
    ANGER("anger", Affects.ALLIES, Reservation.RESERVES, new Color(255, 75, 30), AuraSkillEffect.AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT),
    WRATH("wrath", Affects.ALLIES, Reservation.RESERVES, new Color(170, 215, 255), AuraSkillEffect.AURA_ADDED_KINETIC_DAMAGE_FLAT),
    HATRED("hatred", Affects.ALLIES, Reservation.RESERVES, new Color(70, 235, 220), AuraSkillEffect.AURA_EXTRA_FRAGMENTATION_DAMAGE_PERCENT),
    CLARITY("clarity", Affects.ALLIES, Reservation.RESERVES, new Color(200, 245, 255), AuraSkillEffect.AURA_FLUX_DISSIPATION_PERCENT),
    DETERMINATION("determination", Affects.ALLIES, Reservation.RESERVES, new Color(235, 190, 85), AuraSkillEffect.AURA_ARMOR_DAMAGE_TAKEN_MULT),
    VITALITY("vitality", Affects.ALLIES, Reservation.RESERVES, new Color(255, 105, 140), AuraSkillEffect.AURA_HULL_DAMAGE_TAKEN_MULT),
    HASTE("haste", Affects.ALLIES, Reservation.RESERVES, new Color(130, 255, 190), AuraSkillEffect.AURA_TOP_SPEED_PERCENT,
            AuraSkillEffect.AURA_MANEUVERABILITY_PERCENT),
    GRACE("grace", Affects.ALLIES, Reservation.RESERVES, new Color(80, 205, 115), AuraSkillEffect.AURA_PHASE_CLOAK_ACTIVATION_COST_PERCENT,
            AuraSkillEffect.AURA_PHASE_CLOAK_UPKEEP_COST_PERCENT),
    ENTROPY_PROJECTOR("entropy_projector", Affects.ENEMIES, Reservation.HULL_MOD_EQUIVALENT, new Color(70, 225, 225),
            AuraSkillEffect.ENTROPY_PROJECTOR_ARCS_FLAT);

    public enum Affects {
        ALLIES,
        ENEMIES
    }

    public enum Reservation {
        RESERVES,
        HULL_MOD_EQUIVALENT
    }

    private static final Map<String, Aura> BY_ID = new HashMap<>();
    private static final Map<SkillEffect, Aura> BY_MAIN_EFFECT = new HashMap<>();
    private static final Set<SkillEffect> AURA_MODIFIERS = Set.of(AuraSkillEffect.AURA_EFFECT_PERCENT, AuraSkillEffect.AURA_AREA_OF_EFFECT_PERCENT,
            AuraSkillEffect.AURA_AREA_OF_EFFECT_FLAT, AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, AuraSkillEffect.AURAS_RESERVE_FRAGMENTS,
            AuraSkillEffect.AURAS_COVER_OWN_STRIKECRAFT_AT_ANY_DISTANCE,
            AuraSkillEffect.TERRIFYING_PRESENCE_RANGE_PERCENT, AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT,
            AuraSkillEffect.ENTROPY_PROJECTOR_CHAIN_CHANCE_PERCENT);

    static {
        for (Aura aura : values()) {
            BY_ID.put(aura.id, aura);
            aura.mainEffects.forEach(mainEffect -> BY_MAIN_EFFECT.put(mainEffect, aura));
        }
    }

    private final String id;
    private final Affects affects;
    private final Reservation reservation;
    private final Color colour;
    private final List<SkillEffect> mainEffects;
    private List<String> magnitudeKeys;

    Aura(String id, Affects affects, Reservation reservation, Color colour, SkillEffect... mainEffects) {
        this.id = id;
        this.affects = affects;
        this.reservation = reservation;
        this.colour = colour;
        this.mainEffects = List.of(mainEffects);
    }

    public Color colour() {
        return colour;
    }

    Class<?> listenerType() {
        return mainEffects.get(0) instanceof BackedSkillEffect backed ? backed.backing().listenerType() : null;
    }

    List<String> magnitudeKeys() {
        if (magnitudeKeys == null) {
            magnitudeKeys = mainEffects.stream().map(effect -> effect instanceof BackedSkillEffect backed ? backed.backing() : null)
                    .filter(ListenerEffect.class::isInstance).map(backing -> ((ListenerEffect<?>) backing).magnitudeKey()).toList();
        }
        return magnitudeKeys;
    }

    boolean friendly() {
        return affects == Affects.ALLIES;
    }

    public boolean reserves() {
        return reservation == Reservation.RESERVES;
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

    static Aura withMagnitudeKey(String magnitudeKey) {
        for (Aura aura : values()) {
            if (aura.magnitudeKeys().contains(magnitudeKey)) {
                return aura;
            }
        }
        throw new IllegalArgumentException("no aura uses the magnitude key " + magnitudeKey);
    }

    public static boolean isAuraEffect(SkillEffect effect) {
        return BY_MAIN_EFFECT.containsKey(effect) || AURA_MODIFIERS.contains(effect);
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
        if (!reserves() || !context.showsReservations() || !mainEffects.contains(effect)) {
            return false;
        }
        SkillEffect lastListed = context.lastListedOf(mainEffects);
        return lastListed == null || lastListed == effect;
    }
}
