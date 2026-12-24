package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class NpcBonusScaling {

    static final Set<String> CAMPAIGN_EFFECTS = Set.of("BURN_LEVEL_FLAT", "FUEL_CAPACITY_PERCENT", "FUEL_CAPACITY_MULT", "FUEL_CAPACITY_FLAT",
            "CARGO_CAPACITY_PERCENT", "CARGO_CAPACITY_MULT", "CARGO_CAPACITY_FLAT", "CREW_CAPACITY_PERCENT", "CREW_CAPACITY_MULT", "CREW_CAPACITY_FLAT", "SENSOR_PROFILE_PERCENT",
            "SENSOR_PROFILE_MULT", "SENSOR_STRENGTH_PERCENT", "SENSOR_STRENGTH_FLAT", "CR_RECOVERY_RATE_PERCENT", "REPAIR_RATE_PER_DAY_PERCENT",
            "MIN_CREW_MULT", "MIN_CREW_PERCENT", "MIN_CREW_FLAT", "SUPPLIES_PER_MONTH_MULT", "FUEL_USE_MULT", "CREW_LOSS_PERCENT",
            "CREW_LOSS_MULT", "GROUND_SUPPORT_FLAT", "CORONA_RESISTANCE_MULT", "CARGO_CAPACITY_PER_FIGHTER_BAY", "FUEL_CAPACITY_PER_FIGHTER_BAY",
            "MIN_CREW_PER_FIGHTER_BAY", "MIN_CREW_PERCENT_PER_FIGHTER_BAY", "SUPPLIES_PER_MONTH_PERCENT_PER_FIGHTER_BAY", "FUEL_AND_SUPPLY_USE_MULT_PER_DMOD",
            "LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD", "CREW_LOSS_PERCENT_PER_SHROUDED",
            "SENSOR_PROFILE_PERCENT_PER_SHROUDED_SHIP");
    static final Set<String> COUNT_EFFECTS = Set.of("SYSTEM_CHARGES_FLAT", "SMALL_WEAPON_OP_COST_FLAT", "BALLISTIC_WEAPON_MEDIUM_OP_COST_FLAT",
            "BALLISTIC_WEAPON_LARGE_OP_COST_FLAT");
    static final Set<String> DRAWBACK_PARAMETER_EFFECTS = Set.of("WEAPON_RANGE_THRESHOLD_FLAT", "CONVERTED_HANGAR_REFIT_TIME_MULT",
            "CONVERTED_HANGAR_REPLACEMENT_RATE_MULT", "CONVERTED_HANGAR_RELAUNCH_TIME_FLAT", "CONVERTED_HANGAR_MIN_CREW_FLAT", "CONVERTED_HANGAR_DEPLOYMENT_COST_FLAT");
    public static final Set<String> UNSCALED_EFFECTS = Stream.of(CAMPAIGN_EFFECTS, COUNT_EFFECTS, DRAWBACK_PARAMETER_EFFECTS)
            .flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    public static final NpcBonusScaling NONE = new NpcBonusScaling(1f, Map.of());

    private final float bonusScale;
    private final Map<SkillEffect, Float> factors;

    private NpcBonusScaling(float bonusScale, Map<SkillEffect, Float> factors) {
        this.bonusScale = bonusScale;
        this.factors = factors;
    }

    public static NpcBonusScaling of(float bonusScale, List<EffectContribution> contributions) {
        if (Float.compare(bonusScale, 1f) == 0) {
            return NONE;
        }
        Map<SkillEffect, Float> bonusTotals = new HashMap<>();
        for (EffectContribution contribution : contributions) {
            if (contribution.countsTowardBonusScale()) {
                addScalableBonuses(bonusTotals, contribution.effects());
            }
        }
        Map<SkillEffect, Float> effectFactors = new HashMap<>();
        bonusTotals.forEach((effect, bonusTotal) -> effectFactors.put(effect, factor(effect.statMode(), bonusTotal, bonusScale)));
        return new NpcBonusScaling(bonusScale, Collections.unmodifiableMap(effectFactors));
    }

    private static void addScalableBonuses(Map<SkillEffect, Float> bonusTotals, List<SkillTypeEffect> effects) {
        for (SkillTypeEffect effect : effects) {
            if (!effect.effect().isMultiplicative() && isScalableBonus(effect.effect(), effect.magnitude())) {
                bonusTotals.merge(effect.effect(), effect.magnitude(), Float::sum);
            }
        }
    }

    public float scaled(EffectContribution contribution, SkillEffect effect, float magnitude) {
        if (Float.compare(bonusScale, 1f) == 0 || !contribution.bonusScaled() || !isScalableBonus(effect, magnitude)) {
            return magnitude;
        }
        if (effect.isMultiplicative()) {
            return magnitude * factor(effect.statMode(), magnitude, bonusScale);
        }
        return magnitude * factors.getOrDefault(effect, 1f);
    }

    static boolean isScalableBonus(SkillEffect effect, float magnitude) {
        if (effect.statMode() == null || UNSCALED_EFFECTS.contains(effect.name()) || Float.compare(magnitude, 0f) == 0) {
            return false;
        }
        return (magnitude > 0f) != effect.lowerIsBetter();
    }

    public static float factor(StatMode mode, float bonusTotal, float bonusScale) {
        if (bonusTotal >= 0f || mode == StatMode.FLAT) {
            return bonusScale;
        }
        float reduction = Math.min(1f, -bonusTotal / 100f);
        float scaledReduction = 1f - (float) Math.pow(1f - reduction, bonusScale);
        return scaledReduction / reduction;
    }
}
