package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import org.json.JSONObject;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

record NpcWeaponMeasures(Map<NpcWeaponAxis, Float> rawByAxis, boolean missileLike, boolean guided, boolean limitedAmmo, float hitStrength,
                         float shieldSpike) {

    static final float BEAM_HIT_STRENGTH_SHARE = 0.5f;
    static final float SOFT_FLUX_SHARE = 0.25f;
    static final float LIMITED_AMMO_BURST_MULT = 1.5f;
    static final float LIMITED_AMMO_PRESSURE_SHARE = 0.25f;
    static final float FLUX_EFFICIENCY_FLOOR = 0.5f;
    static final float STEADY_VOLLEY_SECONDS = 2f;
    static final float POINT_DEFENSE_TURN_RATE_REFERENCE = 100f;
    static final float SECONDARY_POINT_DEFENSE_HINT_WEIGHT = 0.6f;
    static final float FRAGMENTATION_POINT_DEFENSE_MULT = 1.25f;
    static final float STRIKE_HINT_MULT = 2f;
    private static final Set<AIHints> GUIDANCE_HINTS = EnumSet.of(AIHints.DO_NOT_AIM, AIHints.GUIDED_POOR, AIHints.HEATSEEKER);
    private static final Set<AIHints> MAIN_POINT_DEFENSE_HINTS = EnumSet.of(AIHints.PD, AIHints.PD_ONLY);
    private static final Set<AIHints> SECONDARY_POINT_DEFENSE_HINTS = EnumSet.of(AIHints.PD_ALSO, AIHints.ANTI_FTR);
    private static final Set<AIHints> STRIKE_HINTS = EnumSet.of(AIHints.STRIKE, AIHints.BOMB);
    private static final Set<DamageType> SHIELD_SPIKE_DAMAGE_TYPES = EnumSet.of(DamageType.KINETIC, DamageType.ENERGY);
    private static final String SOFT_FLUX_TAG = "damage_soft_flux";
    private static final String BEHAVIOR_KEY = "behavior";
    private static final String MIRV_BEHAVIOR = "MIRV";
    private static final String SUBMUNITION_DAMAGE_KEY = "damage";

    NpcWeaponMeasures {
        rawByAxis = Collections.unmodifiableMap(new EnumMap<>(rawByAxis));
    }

    float raw(NpcWeaponAxis axis) {
        return rawByAxis.getOrDefault(axis, 0f);
    }

    static NpcWeaponMeasures of(WeaponSpecAPI spec) {
        Set<AIHints> hints = hintsOf(spec);
        FiringStats firing = FiringStats.of(spec);
        boolean guided = isGuided(hints);
        boolean missileLike = guided || spec.usesAmmo() && !spec.isBeam() && firing.fluxPerDamage() <= 0f;
        DamageType damageType = spec.getDamageType() == null ? DamageType.OTHER : spec.getDamageType();
        Map<NpcWeaponAxis, Float> rawByAxis = new EnumMap<>(NpcWeaponAxis.class);
        rawByAxis.put(NpcWeaponAxis.BURST, burst(firing));
        rawByAxis.put(NpcWeaponAxis.SUSTAIN, sustain(firing));
        rawByAxis.put(NpcWeaponAxis.SHIELD_PRESSURE, shieldPressure(firing, damageType, spec.isBeam()));
        rawByAxis.put(NpcWeaponAxis.ARMOUR_CRACKING, firing.hitStrength() * damageType.getArmorMult());
        rawByAxis.put(NpcWeaponAxis.DISABLE, disable(firing));
        rawByAxis.put(NpcWeaponAxis.POINT_DEFENSE, pointDefense(firing, hints, damageType, spec.getTurnRate()));
        rawByAxis.put(NpcWeaponAxis.RANGE, missileLike ? 0f : positive(spec.getMaxRange()));
        rawByAxis.put(NpcWeaponAxis.STRIKE, strike(firing, hints, damageType));
        return new NpcWeaponMeasures(rawByAxis, missileLike, guided, firing.limitedAmmo(), firing.hitStrength(),
                shieldSpike(firing, damageType, dealsSoftFlux(spec)));
    }

    private record FiringStats(float dps, float sustainedDps, float fluxPerDamage, float hitStrength, float volleyDamage, float empPerSecond,
                               boolean limitedAmmo) {

        static FiringStats of(WeaponSpecAPI spec) {
            DerivedWeaponStatsAPI derived = spec.getDerivedStats();
            boolean limitedAmmo = spec.usesAmmo() && spec.getMaxAmmo() > 0 && spec.getAmmoPerSecond() <= 0f;
            if (derived == null) {
                return new FiringStats(0f, 0f, 0f, 0f, 0f, 0f, limitedAmmo);
            }
            float dps = positive(derived.getDps());
            float burstDamage = positive(derived.getBurstDamage());
            float triggerPullDamage = spec.isBeam() ? beamDps(derived, dps, burstDamage) * BEAM_HIT_STRENGTH_SHARE
                    : positive(derived.getDamagePerShot());
            float hitStrength = spec.isBeam() ? triggerPullDamage : projectileHitStrength(spec.getProjectileSpec(), triggerPullDamage);
            float sustainedDps = limitedAmmo ? 0f : Math.min(dps, positive(derived.getSustainedDps()));
            return new FiringStats(dps, sustainedDps, positive(derived.getFluxPerDam()), hitStrength, Math.max(triggerPullDamage, burstDamage),
                    empPerSecond(derived), limitedAmmo);
        }

        private static float beamDps(DerivedWeaponStatsAPI derived, float dps, float burstDamage) {
            float burstFireDuration = positive(derived.getBurstFireDuration());
            return burstDamage > 0f && burstFireDuration > 0f ? burstDamage / burstFireDuration : dps;
        }

        private static float projectileHitStrength(Object projectileSpec, float triggerPullDamage) {
            if (projectileSpec instanceof MissileSpecAPI missileSpec) {
                return singleHitDamage(missileSpec.getBehaviorJSON(), missileSpec.getDamage(), triggerPullDamage);
            }
            if (projectileSpec instanceof ProjectileSpecAPI shotSpec) {
                return singleHitDamage(shotSpec.getBehaviorJSON(), shotSpec.getDamage(), triggerPullDamage);
            }
            return triggerPullDamage;
        }

        private static float singleHitDamage(JSONObject behavior, DamageAPI projectileDamage, float triggerPullDamage) {
            if (behavior != null && MIRV_BEHAVIOR.equals(behavior.optString(BEHAVIOR_KEY)) && behavior.has(SUBMUNITION_DAMAGE_KEY)) {
                return positive((float) behavior.optDouble(SUBMUNITION_DAMAGE_KEY, 0d));
            }
            return projectileDamage == null ? triggerPullDamage : positive(projectileDamage.getDamage());
        }

        private static float empPerSecond(DerivedWeaponStatsAPI derived) {
            float empPerSecond = derived.getEmpPerSecond();
            boolean empWithoutDamage = derived.getDamagePerShot() <= 0f && derived.getEmpPerShot() > 0f;
            if (Float.isNaN(empPerSecond) || empWithoutDamage) {
                return positive(derived.getEmpPerShot() * derived.getRoF());
            }
            return positive(empPerSecond);
        }

        float fluxEfficiency() {
            return 1f / (FLUX_EFFICIENCY_FLOOR + fluxPerDamage);
        }
    }

    private static float burst(FiringStats firing) {
        return firing.volleyDamage() * (firing.limitedAmmo() ? LIMITED_AMMO_BURST_MULT : 1f);
    }

    private static float sustain(FiringStats firing) {
        if (firing.sustainedDps() <= 0f || firing.dps() <= 0f) {
            return 0f;
        }
        float sustainedShare = firing.sustainedDps() / firing.dps();
        float steadiness = 1f / (1f + firing.volleyDamage() / firing.dps() / STEADY_VOLLEY_SECONDS);
        return (float) Math.sqrt(firing.sustainedDps()) * sustainedShare * steadiness * firing.fluxEfficiency();
    }

    private static float shieldPressure(FiringStats firing, DamageType damageType, boolean beam) {
        float pressureDps = firing.limitedAmmo() ? firing.dps() * LIMITED_AMMO_PRESSURE_SHARE : firing.sustainedDps();
        float hardFluxShare = beam ? SOFT_FLUX_SHARE : 1f;
        return damageType.getShieldMult() * hardFluxShare * firing.fluxEfficiency() * (float) Math.sqrt(pressureDps);
    }

    private static float shieldSpike(FiringStats firing, DamageType damageType, boolean softFlux) {
        if (!SHIELD_SPIKE_DAMAGE_TYPES.contains(damageType)) {
            return 0f;
        }
        return firing.volleyDamage() * damageType.getShieldMult() * (softFlux ? SOFT_FLUX_SHARE : 1f);
    }

    private static boolean dealsSoftFlux(WeaponSpecAPI spec) {
        Set<String> tags = spec.getTags();
        return spec.isBeam() || tags != null && tags.contains(SOFT_FLUX_TAG);
    }

    private static float disable(FiringStats firing) {
        float empAndDamage = firing.empPerSecond() + firing.dps();
        return empAndDamage <= 0f ? 0f : firing.empPerSecond() * firing.empPerSecond() / empAndDamage;
    }

    private static float pointDefense(FiringStats firing, Set<AIHints> hints, DamageType damageType, float turnRate) {
        float hintWeight;
        if (!Collections.disjoint(hints, MAIN_POINT_DEFENSE_HINTS)) {
            hintWeight = 1f;
        } else if (!Collections.disjoint(hints, SECONDARY_POINT_DEFENSE_HINTS)) {
            hintWeight = SECONDARY_POINT_DEFENSE_HINT_WEIGHT;
        } else {
            return 0f;
        }
        float turnFactor = 1f + positive(turnRate) / POINT_DEFENSE_TURN_RATE_REFERENCE;
        float damageTypeFactor = damageType == DamageType.FRAGMENTATION ? FRAGMENTATION_POINT_DEFENSE_MULT : 1f;
        return hintWeight * turnFactor * damageTypeFactor * (float) Math.sqrt(Math.max(1f, firing.dps()));
    }

    private static float strike(FiringStats firing, Set<AIHints> hints, DamageType damageType) {
        float largeShipMult = (damageType.getArmorMult() + damageType.getHullMult()) / 2f;
        float hintMult = Collections.disjoint(hints, STRIKE_HINTS) ? 1f : STRIKE_HINT_MULT;
        return firing.hitStrength() * largeShipMult * hintMult;
    }

    static boolean isGuided(Set<AIHints> hints) {
        return !Collections.disjoint(hints, GUIDANCE_HINTS);
    }

    static Set<AIHints> hintsOf(WeaponSpecAPI spec) {
        Set<AIHints> hints = spec.getAIHints();
        return hints == null ? Set.of() : hints;
    }

    private static float positive(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) || value < 0f ? 0f : value;
    }
}
