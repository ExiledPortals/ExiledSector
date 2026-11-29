package exiledsector.skills.skilleffect.aura;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public enum Aura {

    AUXILIARY_SCREEN("auxiliary_screen", AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT),
    DMOD_ARMOR("dmod_armor", AuraSkillEffect.ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD),
    DMOD_TOP_SPEED("dmod_top_speed", AuraSkillEffect.ALLY_TOP_SPEED_PERCENT_PER_DMOD),
    REPAIR_COORDINATOR("repair_coordinator", AuraSkillEffect.REPAIR_COORDINATOR_ARMOR_PERCENT),
    HARMONIC_TUNING("harmonic_tuning", AuraSkillEffect.ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT),
    TERRIFYING_PRESENCE("terrifying_presence", AuraSkillEffect.TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT),
    RATE_OF_FIRE("rate_of_fire", AuraSkillEffect.RATE_OF_FIRE_AURA_MULT),
    DISABLED_ENEMY_DAMAGE("disabled_enemy_damage", AuraSkillEffect.DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT),
    MALFUNCTION("malfunction", AuraSkillEffect.MALFUNCTION_AURA_PERCENT),
    GRAVITY_DRAG("gravity_drag", AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT, AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT),
    ENTROPY_PROJECTOR("entropy_projector", AuraSkillEffect.ENTROPY_PROJECTOR_ARCS_FLAT);

    private static final Map<String, Aura> BY_ID = new HashMap<>();
    private static final Map<SkillEffect, Aura> BY_MAIN_EFFECT = new HashMap<>();

    static {
        for (Aura aura : values()) {
            BY_ID.put(aura.id, aura);
            aura.mainEffects.forEach(mainEffect -> BY_MAIN_EFFECT.put(mainEffect, aura));
        }
    }

    private final String id;
    private final List<SkillEffect> mainEffects;

    Aura(String id, SkillEffect... mainEffects) {
        this.id = id;
        this.mainEffects = List.of(mainEffects);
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
        if (!context.showsReservations()) {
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
