package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DamageTakenCaps {

    public static final float MAX_REDUCTION_PERCENT = 80f;
    private static final float MIN_DAMAGE_TAKEN_FACTOR = 1f - MAX_REDUCTION_PERCENT / 100f;
    private static final float CORRECTION_TOLERANCE = 1e-4f;

    public record Cap(String engineStat, SkillEffect correctionEffect, SkillEffect compensationEffect, Set<SkillEffect> contributingEffects) {

        public boolean adjusts(SkillEffect effect) {
            return effect == correctionEffect || effect == compensationEffect;
        }
    }

    public record Reached(List<Cap> caps, Map<SkillEffect, Float> adjustments) {

        public static final Reached NONE = new Reached(List.of(), Map.of());
    }

    public static final List<Cap> CAPS = List.of(
            new Cap("hull", DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT, null, Set.of(DefenseSkillEffect.DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.DAMAGE_TAKEN_MULT, DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT, DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT)),
            new Cap("armor", DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_PERCENT, null, Set.of(DefenseSkillEffect.DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.DAMAGE_TAKEN_MULT, DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT, DefenseSkillEffect.ARMOR_DAMAGE_TAKEN_PERCENT)),
            new Cap("shield", ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_PERCENT, null, Set.of(DefenseSkillEffect.DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.DAMAGE_TAKEN_MULT, DefenseSkillEffect.DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT, ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_MULT,
                    ShieldSkillEffect.SHIELD_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_MULT)),
            new Cap("emp", DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT, null, Set.of(DefenseSkillEffect.EMP_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.EMP_DAMAGE_TAKEN_MULT, ScarSkillEffect.SCAR_EMP_DAMAGE_TAKEN_MULT)),
            shieldDamageType("kineticShield", DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.KINETIC_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_MULT),
            armorHullDamageType("kinetic", DefenseSkillEffect.KINETIC_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.KINETIC_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_MULT),
            shieldDamageType("highExplosiveShield", DefenseSkillEffect.HIGH_EXPLOSIVE_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.HIGH_EXPLOSIVE_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_HIGH_EXPLOSIVE_DAMAGE_TAKEN_MULT),
            armorHullDamageType("highExplosive", DefenseSkillEffect.HIGH_EXPLOSIVE_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.HIGH_EXPLOSIVE_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_HIGH_EXPLOSIVE_DAMAGE_TAKEN_MULT),
            shieldDamageType("energyShield", DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.ENERGY_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_ENERGY_DAMAGE_TAKEN_MULT),
            armorHullDamageType("energy", DefenseSkillEffect.ENERGY_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.ENERGY_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_ENERGY_DAMAGE_TAKEN_MULT),
            shieldDamageType("fragmentationShield", DefenseSkillEffect.FRAGMENTATION_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.FRAGMENTATION_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_FRAGMENTATION_DAMAGE_TAKEN_MULT),
            armorHullDamageType("fragmentation", DefenseSkillEffect.FRAGMENTATION_DAMAGE_TAKEN_PERCENT,
                    DefenseSkillEffect.FRAGMENTATION_ARMOR_HULL_DAMAGE_TAKEN_PERCENT, ScarSkillEffect.SCAR_FRAGMENTATION_DAMAGE_TAKEN_MULT));

    private DamageTakenCaps() {
    }

    private static Cap shieldDamageType(String engineStat, SkillEffect bothSides, SkillEffect armorHullSide, SkillEffect scar) {
        return new Cap(engineStat, bothSides, armorHullSide, Set.of(bothSides, scar));
    }

    private static Cap armorHullDamageType(String engineStat, SkillEffect bothSides, SkillEffect armorHullSide, SkillEffect scar) {
        return new Cap(engineStat, armorHullSide, null, Set.of(bothSides, armorHullSide, scar));
    }

    public static boolean exceedsCap(float percentTotal, float multiplierProduct) {
        return damageTakenFactor(percentTotal, multiplierProduct) < MIN_DAMAGE_TAKEN_FACTOR - CORRECTION_TOLERANCE;
    }

    public static float correctionPercent(float percentTotal, float multiplierProduct) {
        if (multiplierProduct <= 0f || !exceedsCap(percentTotal, multiplierProduct)) {
            return 0f;
        }
        return SkillEffectSupport.magnitudeFrom(MIN_DAMAGE_TAKEN_FACTOR / multiplierProduct) - percentTotal;
    }

    private static float damageTakenFactor(float percentTotal, float multiplierProduct) {
        return Math.max(0f, 1f + percentTotal / 100f) * multiplierProduct;
    }

    public static Map<SkillEffect, Float> capped(Map<SkillEffect, Float> totals, Reached reached) {
        Map<SkillEffect, Float> capped = new LinkedHashMap<>(totals);
        reached.adjustments().forEach((effect, adjustment) -> capped.merge(effect, adjustment, Float::sum));
        return capped;
    }

    public static Reached reachedBy(Map<SkillEffect, Float> totals) {
        Map<SkillEffect, Float> working = new LinkedHashMap<>(totals);
        Map<SkillEffect, Float> adjustments = new LinkedHashMap<>();
        List<Cap> reachedCaps = new ArrayList<>();
        for (Cap cap : CAPS) {
            float correction = correctionFor(cap, working);
            if (correction <= CORRECTION_TOLERANCE) {
                continue;
            }
            reachedCaps.add(cap);
            adjust(working, adjustments, cap.correctionEffect(), correction);
            if (cap.compensationEffect() != null) {
                adjust(working, adjustments, cap.compensationEffect(), -correction);
            }
        }
        if (reachedCaps.isEmpty()) {
            return Reached.NONE;
        }
        adjustments.values().removeIf(adjustment -> Math.abs(adjustment) <= CORRECTION_TOLERANCE);
        return new Reached(List.copyOf(reachedCaps), Collections.unmodifiableMap(adjustments));
    }

    private static float correctionFor(Cap cap, Map<SkillEffect, Float> totals) {
        float percentTotal = 0f;
        float multiplierProduct = 1f;
        boolean contributes = false;
        for (SkillEffect effect : cap.contributingEffects()) {
            Float total = totals.get(effect);
            if (total == null) {
                continue;
            }
            contributes = true;
            if (effect.isMultiplicative()) {
                multiplierProduct *= SkillEffectSupport.multFrom(total);
            } else {
                percentTotal += total;
            }
        }
        return contributes ? correctionPercent(percentTotal, multiplierProduct) : 0f;
    }

    private static void adjust(Map<SkillEffect, Float> working, Map<SkillEffect, Float> adjustments, SkillEffect effect, float amount) {
        working.merge(effect, amount, Float::sum);
        adjustments.merge(effect, amount, Float::sum);
    }
}
