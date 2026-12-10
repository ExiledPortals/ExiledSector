package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ConditionalStatEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.GatedStatEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.TopSpeedShare;
import exiledsector.skills.skilleffect.weapon.CriticalHitStatEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.flag;
import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.reductionListener;
import static exiledsector.skills.skilleffect.Backings.multiplierListener;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicStat;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;
import static exiledsector.skills.skilleffect.StatTarget.stat;

public enum ShieldSkillEffect implements BackedSkillEffect {

    REMOVE_SHIELD {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            ship.setShield(ShieldAPI.ShieldType.NONE, 0f, 1f, 1f);
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return noShieldsReason(currentShieldType);
        }
    },
    CREATE_FRONT_SHIELD_IF_NONE {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            if (ship.getShield() == null && !isPhaseHull(ship)) {
                ship.setShield(ShieldAPI.ShieldType.FRONT, MAKESHIFT_SHIELD_UPKEEP, MAKESHIFT_SHIELD_EFFICIENCY, MAKESHIFT_SHIELD_ARC);
            }
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return phaseHullReason(currentShieldType);
        }
    },
    CONVERT_SHIELD_TO_FRONT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            convertShield(ship, ShieldAPI.ShieldType.FRONT);
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return shieldConversionBlockReason(currentShieldType, ShieldAPI.ShieldType.FRONT, "node.block.hasFrontShield");
        }
    },
    CONVERT_SHIELD_TO_OMNI {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            convertShield(ship, ShieldAPI.ShieldType.OMNI);
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return shieldConversionBlockReason(currentShieldType, ShieldAPI.ShieldType.OMNI, "node.block.hasOmniShield");
        }
    },
    REPLACE_PHASE_CLOAK_WITH_CONCORD_SHIELD(new ConcordShieldBacking()),
    SHIELD_ARC_FIXED {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            ShieldAPI shield = ship.getShield();
            if (shield != null && hasShields(shield.getType())) {
                shield.setArc(magnitude);
            }
        }
    },
    SHIELD_ARC_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getShieldArcBonus), StatNames.SHIELD_ARC, false)),
    SHIELD_ARC_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getShieldArcBonus), StatNames.SHIELD_ARC, false)),
    SHIELD_ARC_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getShieldArcBonus), StatNames.SHIELD_ARC, false)),
    SHIELD_ABSORPTION_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getShieldAbsorptionMult), StatNames.DAMAGE_TAKEN_BY_SHIELDS, true)),
    SHIELD_DAMAGE_TAKEN_MULT(statEffect(MULT, liveStat(MutableShipStatsAPI::getShieldDamageTakenMult), StatNames.DAMAGE_TAKEN_BY_SHIELDS, true)),
    SHIELD_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getShieldDamageTakenMult), StatNames.DAMAGE_TAKEN_BY_SHIELDS, true)),
    SHIELD_DAMAGE_TAKEN_WITHOUT_CAPTAIN_MULT(GatedStatEffect.withoutCaptain(MULT, liveStat(MutableShipStatsAPI::getShieldDamageTakenMult), true)),
    UNSTABLE_SHIELD_DAMAGE_TAKEN_MULT(multiplierListener(UnstableShieldsListener.DAMAGE_TAKEN_PERCENT_KEY, UnstableShieldsListener.class,
            UnstableShieldsListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            UnstableShieldsListener.Timings timings = UnstableShieldsListener.UNSTEADY;
            return EffectText.msg(this).arg("value", Math.abs(magnitude))
                    .arg("max", magnitude + UnstableShieldsListener.INSTABILITY_SWING_PERCENT)
                    .arg("hold", timings.holdSeconds()).arg("destabilise", timings.destabiliseSeconds())
                    .arg("delay", timings.recoveryDelaySeconds()).arg("recover", timings.recoverySeconds()).styled();
        }

        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public boolean invertsDescriptionColours() {
            return false;
        }
    },
    UNSTABLE_SHIELD_STEADY(flag(UnstableShieldsListener.STEADY_FLAG_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            UnstableShieldsListener.Timings timings = UnstableShieldsListener.STEADY;
            return EffectText.msg(this).arg("hold", timings.holdSeconds()).arg("destabilise", timings.destabiliseSeconds())
                    .arg("delay", timings.recoveryDelaySeconds()).arg("recover", timings.recoverySeconds()).styled();
        }
    },
    SHIELD_DAMAGE_TAKEN_AT_SPEED_PERCENT(ConditionalStatEffect.damageTaken(PERCENT, liveStat(MutableShipStatsAPI::getShieldDamageTakenMult),
            StatNames.DAMAGE_TAKEN_BY_SHIELDS, ShieldSkillEffect::isMovingFast)) {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public boolean invertsDescriptionColours() {
            return false;
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.abs(magnitude)).arg("speed", FAST_TOP_SPEED_SHARE * 100f).styled();
        }
    },
    HOLD_FIRE_SHIELD_DAMAGE_REDUCTION_PERCENT(listener(HoldFireShieldListener.REDUCTION_PERCENT_KEY, HoldFireShieldListener.class,
            HoldFireShieldListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("seconds", HoldFireShieldListener.TAPER_SECONDS).styled();
        }
    },
    SHIELD_PIERCE_CHANCE_PERCENT(statEffect(PERCENT, dynamicStat(Stats.SHIELD_PIERCED_MULT), "stat.empArcShieldPierceChance", true)),
    SHIELD_PIERCE_CHANCE_MULT(statEffect(MULT, dynamicStat(Stats.SHIELD_PIERCED_MULT), "stat.empArcShieldPierceChance", true)),
    SHIELD_UPKEEP_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getShieldUpkeepMult), "stat.shieldFluxUpkeep", true)),
    SHIELD_UPKEEP_MULT(statEffect(MULT, stat(MutableShipStatsAPI::getShieldUpkeepMult), "stat.shieldFluxUpkeep", true)),
    SHIELD_UPKEEP_AT_LOW_SPEED_PERCENT(new ConditionalStatEffect(PERCENT, stat(MutableShipStatsAPI::getShieldUpkeepMult),
            "stat.shieldFluxUpkeep", ShieldSkillEffect::isMovingSlowly)) {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public boolean invertsDescriptionColours() {
            return false;
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.abs(magnitude)).arg("speed", SLOW_TOP_SPEED_SHARE * 100f).styled();
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return noShieldsReason(currentShieldType);
        }
    },
    SHIELD_TURN_RATE_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getShieldTurnRateMult), "stat.shieldTurnRate", false)),
    SHIELD_RAISE_RATE_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getShieldUnfoldRateMult), "stat.shieldRaiseRate", false)),
    SHIELD_SOFT_FLUX_CONVERSION_PERCENT(statEffect(PERCENT, new StatTarget.PercentagePoints(MutableShipStatsAPI::getShieldSoftFluxConversion),
            "stat.shieldSoftFluxConversion", false)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    SHIELD_DAMAGE_SHARED_PERCENT(listener(SharedShieldDamageListener.SHARED_PERCENT_KEY,
            SharedShieldDamageListener.class, SharedShieldDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.min(magnitude, SharedShieldDamageListener.MAX_SHARED_PERCENT))
                    .arg("range", Math.round(SharedShieldDamageListener.RANGE)).styled();
        }
    },
    SHIELD_DAMAGE_PASSED_TO_ALLY_PERCENT(listener(SharedShieldDamageListener.PASSED_PERCENT_KEY,
            SharedShieldDamageListener.class, SharedShieldDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.min(magnitude, SharedShieldDamageListener.MAX_SHARED_PERCENT))
                    .arg("range", Math.round(SharedShieldDamageListener.RANGE)).styled();
        }
    },
    SHIELD_DEFLECT_CHANCE_PERCENT(listener(ShieldDeflectionListener.CHANCE_PERCENT_KEY, ShieldDeflectionListener.class,
            ShieldDeflectionListener::new)),
    SHIELD_DAMAGE_TAKEN_ARMOR_EFFECTIVENESS_PERCENT(listener(ShieldArmorShareListener.EFFECTIVENESS_PERCENT_KEY,
            ShieldArmorShareListener.class, ShieldArmorShareListener::new)),
    ENERGY_SHIELD_PHASE_THROUGH_CHANCE_PERCENT(listener(ShieldPhaseThroughListener.ENERGY_CHANCE_PERCENT_KEY,
            ShieldPhaseThroughListener.class, ShieldPhaseThroughListener::new)),
    BALLISTIC_SHIELD_PHASE_THROUGH_CHANCE_PERCENT(listener(ShieldPhaseThroughListener.BALLISTIC_CHANCE_PERCENT_KEY,
            ShieldPhaseThroughListener.class, ShieldPhaseThroughListener::new)),
    SHIELD_CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT(CriticalHitStatEffect.criticalTaken(PERCENT, CriticalHits.Stat.EXTRA_DAMAGE_TAKEN_ON_SHIELDS)),
    SHIELD_DAMAGE_TAKEN_FROM_AUTOMATED_MULT(reductionListener(AutomatedShieldDamageListener.REDUCTION_PERCENT_KEY,
            AutomatedShieldDamageListener.class, AutomatedShieldDamageListener::new)),
    SHIELD_ABSORB_RATE_OF_FIRE_PERCENT(listener(AbsorbReserveListener.RATE_OF_FIRE_PERCENT_KEY,
            AbsorbReserveListener.class, AbsorbReserveListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude).arg("full", AbsorbReserveListener.FULL_RESERVE)
                    .arg("drain", AbsorbReserveListener.DRAIN_PER_SECOND)
                    .arg("max", AbsorbReserveListener.maxReserve(context.magnitudeOf(SHIELD_ABSORB_MAX_RESERVE_PERCENT))).styled();
        }
    },
    SHIELD_ABSORB_MAX_RESERVE_PERCENT(listener(AbsorbReserveListener.MAX_RESERVE_PERCENT_KEY,
            AbsorbReserveListener.class, AbsorbReserveListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(SHIELD_ABSORB_RATE_OF_FIRE_PERCENT);
        }
    },
    SHIELD_DAMAGE_ABSORBED_BY_FRAGMENTS_PERCENT(listener(FractalShieldListener.ABSORBED_PERCENT_KEY, FractalShieldListener.class,
            FractalShieldListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.min(magnitude, FractalShieldListener.MAX_ABSORBED_PERCENT))
                    .arg("damage", FractalShieldListener.DAMAGE_PER_FRAGMENT).styled();
        }
    },
    DYNAMIC_GRID_ENERGY_WEAPON_BONUS_PERCENT(listener(DynamicGridListener.ENERGY_BONUS_PERCENT_KEY, DynamicGridListener.class,
            DynamicGridListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return DynamicGridListener.SHIELDS_DOWN_SECONDS.withShipSizeArgs(EffectText.msg(this).arg("value", magnitude)).styled();
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return noShieldsReason(currentShieldType);
        }
    };

    public static final float MAKESHIFT_SHIELD_UPKEEP = 0.5f;
    public static final float MAKESHIFT_SHIELD_EFFICIENCY = 1.2f;
    public static final float MAKESHIFT_SHIELD_ARC = 90f;
    static final float FAST_TOP_SPEED_SHARE = 0.75f;
    static final float SLOW_TOP_SPEED_SHARE = 0.1f;

    public static final int SHIELD_DAMAGE_PASSED_TO_ALLY_RANGE = Math.round(SharedShieldDamageListener.RANGE);

    private final EffectBacking backing;

    ShieldSkillEffect() {
        this(null);
    }

    ShieldSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }

    public static ShieldAPI.ShieldType resolveDisplayShieldType(ShieldAPI.ShieldType baseType, List<SkillEffect> effectsInAllocationOrder) {
        ShieldAPI.ShieldType type = baseType;
        for (SkillEffect effect : effectsInAllocationOrder) {
            type = shieldTypeAfter(type, effect);
        }
        return type;
    }

    public static Float resolveFixedShieldArc(ShieldAPI.ShieldType baseType, List<SkillTypeEffect> effectsInAllocationOrder) {
        ShieldAPI.ShieldType type = baseType;
        Float fixedArc = null;
        for (SkillTypeEffect applied : effectsInAllocationOrder) {
            ShieldAPI.ShieldType typeAfter = shieldTypeAfter(type, applied.effect());
            if (applied.effect() == SHIELD_ARC_FIXED && hasShields(typeAfter)) {
                fixedArc = applied.magnitude();
            } else if (!hasShields(type) || !hasShields(typeAfter)) {
                fixedArc = null;
            }
            type = typeAfter;
        }
        return hasShields(type) ? fixedArc : null;
    }

    private static ShieldAPI.ShieldType shieldTypeAfter(ShieldAPI.ShieldType type, SkillEffect effect) {
        if (effect == REMOVE_SHIELD) {
            return ShieldAPI.ShieldType.NONE;
        }
        if (effect == CREATE_FRONT_SHIELD_IF_NONE && type == ShieldAPI.ShieldType.NONE) {
            return ShieldAPI.ShieldType.FRONT;
        }
        if (effect == CONVERT_SHIELD_TO_FRONT && hasShields(type)) {
            return ShieldAPI.ShieldType.FRONT;
        }
        if (effect == CONVERT_SHIELD_TO_OMNI && hasShields(type)) {
            return ShieldAPI.ShieldType.OMNI;
        }
        return type;
    }

    static boolean isMovingFast(ShipAPI ship) {
        return TopSpeedShare.isAbove(ship, ship.getMaxSpeedWithoutBoost(), FAST_TOP_SPEED_SHARE);
    }

    static boolean isMovingSlowly(ShipAPI ship) {
        return TopSpeedShare.isBelow(ship, ship.getMaxSpeedWithoutBoost(), SLOW_TOP_SPEED_SHARE);
    }

    private static boolean hasShields(ShieldAPI.ShieldType type) {
        return type == ShieldAPI.ShieldType.FRONT || type == ShieldAPI.ShieldType.OMNI;
    }

    private static String noShieldsReason(ShieldAPI.ShieldType currentShieldType) {
        return hasShields(currentShieldType) ? null : Translation.text("node.block.noShields");
    }

    private static boolean isPhaseHull(ShipAPI ship) {
        return ship.getHullSpec().getShieldType() == ShieldAPI.ShieldType.PHASE;
    }

    private static String phaseHullReason(ShieldAPI.ShieldType currentShieldType) {
        return currentShieldType == ShieldAPI.ShieldType.PHASE ? Translation.text("node.requires.req_non_phase_hull") : null;
    }

    private static void convertShield(ShipAPI ship, ShieldAPI.ShieldType convertedType) {
        ShieldAPI shield = ship.getShield();
        if (shield != null) {
            shield.setType(convertedType);
        }
    }

    private static String shieldConversionBlockReason(ShieldAPI.ShieldType currentShieldType, ShieldAPI.ShieldType convertedType,
                                                      String alreadyConvertedReasonKey) {
        if (currentShieldType == convertedType) {
            return Translation.text(alreadyConvertedReasonKey);
        }
        return phaseHullReason(currentShieldType);
    }

    private static final class StatNames {
        static final String SHIELD_ARC = "stat.shieldArc";
        static final String DAMAGE_TAKEN_BY_SHIELDS = "stat.damageTakenByShields";

        private StatNames() {
        }
    }
}
