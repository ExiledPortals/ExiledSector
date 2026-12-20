package exiledsector.skills.npc.scoring;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcMobility {

    public static final String MOBILITY_TAG = "mobility";
    public static final float FAST_HULL_FRACTION = 0.3f;
    static final HullSize MAIN_EFFECT_HULL_SIZE = HullSize.CRUISER;
    static final List<HullSize> EFFECT_HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    static final Set<SkillEffect> SPEED_AND_MANEUVER_EFFECTS = Set.of(MovementSkillEffect.TOP_SPEED_PERCENT, MovementSkillEffect.TOP_SPEED_FLAT,
            MovementSkillEffect.TOP_SPEED_MULT, MovementSkillEffect.TOP_SPEED_PER_MAX_CREW_PERCENT, MovementSkillEffect.HYPER_ENGINE_ZERO_FLUX_SPEED_FLAT,
            MovementSkillEffect.MANEUVERABILITY_PERCENT, MovementSkillEffect.MANEUVERABILITY_MULT);
    static final Set<SkillEffect> PERMANENT_SPEED_EFFECTS = Set.of(FluxSkillEffect.ZERO_FLUX_AT_ANY_LEVEL);

    private NpcMobility() {
    }

    public static boolean serves(SkillType type) {
        if (type == null) {
            return false;
        }
        if (type.getTags().contains(MOBILITY_TAG)) {
            return true;
        }
        for (HullSize hullSize : EFFECT_HULL_SIZES) {
            for (SkillTypeEffect typeEffect : type.effectsFor(hullSize)) {
                if (raisesSpeedOrManeuver(typeEffect)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean mainlyServes(SkillType type) {
        if (type == null) {
            return false;
        }
        List<String> tags = type.getTags();
        if (!tags.isEmpty()) {
            return MOBILITY_TAG.equals(tags.get(0));
        }
        List<SkillTypeEffect> effects = type.effectsFor(MAIN_EFFECT_HULL_SIZE);
        return !effects.isEmpty() && raisesSpeedOrManeuver(effects.get(0));
    }

    public static Map<String, Float> dampedFocus(Map<String, Float> roleFocus) {
        Float mobilityWeight = roleFocus.get(MOBILITY_TAG);
        if (mobilityWeight == null || mobilityWeight <= 0f) {
            return roleFocus;
        }
        Map<String, Float> damped = new LinkedHashMap<>(roleFocus);
        damped.put(MOBILITY_TAG, mobilityWeight * FAST_HULL_FRACTION);
        return damped;
    }

    private static boolean raisesSpeedOrManeuver(SkillTypeEffect typeEffect) {
        return PERMANENT_SPEED_EFFECTS.contains(typeEffect.effect())
                || typeEffect.magnitude() > 0f && SPEED_AND_MANEUVER_EFFECTS.contains(typeEffect.effect());
    }
}
