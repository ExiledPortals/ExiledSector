package exiledsector.skills.skilleffect.phase;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.skilleffect.ArcDischarge;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ConditionalStatEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.GatedStatEffect;
import exiledsector.skills.skilleffect.PhaseCloak;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.all;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicMod;
import static exiledsector.skills.skilleffect.StatTarget.dynamicStat;
import static exiledsector.skills.skilleffect.StatTarget.stat;

public enum PhaseSkillEffect implements BackedSkillEffect {

    PHASE_CLOAK_ACTIVATION_COST_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getPhaseCloakActivationCostBonus),
            "stat.phaseCloakActivationCost", true)),
    PHASE_CLOAK_UPKEEP_COST_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus),
            "stat.phaseCloakUpkeepCost", true)),
    PHASE_CLOAK_ACTIVATION_COST_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getPhaseCloakActivationCostBonus),
            "stat.phaseCloakActivationCost", true)),
    PHASE_CLOAK_UPKEEP_COST_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus),
            "stat.phaseCloakUpkeepCost", true)),
    PHASE_CLOAK_UPKEEP_WITHOUT_CAPTAIN_MULT(GatedStatEffect.withoutCaptain(MULT, bonus(MutableShipStatsAPI::getPhaseCloakUpkeepCostBonus), true)),
    NO_PHASE_UPKEEP_NEAR_WRECK_RANGE(listener(WreckShelterListener.RANGE_KEY, WreckShelterListener.class, WreckShelterListener::new)),
    NO_PHASE_UPKEEP_NEAR_WRECK_CAPPED_RANGE(listener(WreckShelterListener.CAPPED_RANGE_KEY, WreckShelterListener.class,
            WreckShelterListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("seconds", WreckShelterListener.CAPPED_SECONDS).styled();
        }
    },
    PHASE_CLOAK_COOLDOWN_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getPhaseCloakCooldownBonus),
            "stat.phaseCloakCooldown", true)),
    PHASE_CLOAK_ACCELERATION_PERCENT(statEffect(FLAT, dynamicMod(Stats.PHASE_CLOAK_ACCEL_MOD), "stat.accelerationWhilePhased", false)) {
        @Override
        public StyledText description(float magnitude) {
            return PERCENT.describeStat(magnitude, "stat.accelerationWhilePhased");
        }
    },
    PHASE_TIMEFLOW_PERCENT(statEffect(PERCENT, dynamicStat(Stats.PHASE_TIME_BONUS_MULT), "stat.phaseTimeFlowBonus", false)),
    PHASE_CLOAK_FLUX_THRESHOLD_PERCENT(statEffect(PERCENT, dynamicMod("phase_cloak_flux_level_for_min_speed_mod"),
            "stat.hardFluxLevelForMinimumPhaseSpeed", false)),
    COMBAT_BOOST_WHILE_PHASED(new ConditionalStatEffect(MULT, all(stat(MutableShipStatsAPI::getFluxDissipation),
            WeaponStatFamily.RATE_OF_FIRE.target(WeaponScope.ALL), WeaponStatFamily.AMMO_REGEN.target(WeaponScope.ALL)),
            "stat.phasedTimeFlowStats", PhaseSkillEffect::isBoostedByPhase)),
    PHASE_TOP_SPEED_PERCENT(new ConditionalStatEffect(PERCENT, stat(MutableShipStatsAPI::getMaxSpeed), "stat.topSpeedWhilePhased",
            PhaseSkillEffect::isBoostedByPhase)),
    FLUX_DISSIPATION_WHILE_PHASED_PERCENT(new ConditionalStatEffect(PERCENT, stat(MutableShipStatsAPI::getFluxDissipation),
            "stat.fluxDissipationWhilePhased", PhaseSkillEffect::isBoostedByPhase)),
    AMMO_REGEN_WHILE_PHASED_PERCENT(new ConditionalStatEffect(PERCENT, WeaponStatFamily.AMMO_REGEN.target(WeaponScope.ALL),
            "stat.ammoRegenWhilePhased", PhaseSkillEffect::isBoostedByPhase)),
    PHASE_ENTRY_ARMOR_REPAIR_PERCENT(listener(PhaseEntryRepairListener.REPAIR_PERCENT_KEY, PhaseEntryRepairListener.class,
            PhaseEntryRepairListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("cap", PhaseEntryRepairListener.DEPLOYMENT_CAP_PERCENT).styled();
        }
    },
    PHASE_ENTRY_HARD_FLUX_TO_SOFT_PERCENT(listener(PhaseEntryFluxShedListener.SHED_PERCENT_KEY, PhaseEntryFluxShedListener.class,
            PhaseEntryFluxShedListener::new)),
    PEAK_TIME_PAUSED_WHILE_PHASED(listener(PhasedPeakTimeListener.PAUSED_KEY, PhasedPeakTimeListener.class, PhasedPeakTimeListener::new)),
    PHASE_UPKEEP_COVERED_BY_FRAGMENTS_PERCENT(listener(PhaseVoidUpkeepListener.COVERED_PERCENT_KEY, PhaseVoidUpkeepListener.class,
            PhaseVoidUpkeepListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.min(magnitude, PhaseVoidUpkeepListener.MAX_COVERED_PERCENT))
                    .arg("range", PhaseVoidUpkeepListener.ALLIED_SWARM_RANGE).arg("flux", PhaseVoidUpkeepListener.FLUX_PER_FRAGMENT).styled();
        }
    },
    PHASE_EXIT_EMP_ARCS_FLAT(listener(PhaseExitArcListener.ARC_COUNT_KEY, PhaseExitArcListener.class, PhaseExitArcListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return ArcDischarge.DAMAGE.withShipSizeArgs(EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude)
                    .arg("range", ArcDischarge.RANGE)).styled();
        }
    },
    PHASE_EXIT_LENS_STRIKES_FLAT(listener(PhaseExitLensStrikeListener.STRIKE_COUNT_KEY, PhaseExitLensStrikeListener.class,
            PhaseExitLensStrikeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude).arg("range", LensStrike.RANGE)
                    .arg("damage", LensStrike.DAMAGE).styled();
        }
    },
    PHASE_EXIT_WEAPON_DAMAGE_PERCENT(listener(PhaseExitDamageListener.DAMAGE_PERCENT_KEY, PhaseExitDamageListener.class,
            PhaseExitDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude)
                    .arg("seconds", PhaseExitDamageListener.taperSeconds(context.magnitudeOf(PHASE_EXIT_WEAPON_DAMAGE_DURATION_PERCENT))).styled();
        }
    },
    PHASE_EXIT_WEAPON_DAMAGE_DURATION_PERCENT(listener(PhaseExitDamageListener.DURATION_PERCENT_KEY, PhaseExitDamageListener.class,
            PhaseExitDamageListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(PHASE_EXIT_WEAPON_DAMAGE_PERCENT);
        }
    },
    PHASE_EXIT_CRITICAL_STRIKE_CHANCE_PERCENT(listener(PhaseExitCritListener.CHANCE_PERCENT_KEY, PhaseExitCritListener.class,
            PhaseExitCritListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("seconds", PhaseExitCritListener.WINDOW_SECONDS).styled();
        }
    },
    GRAND_ENTRANCE_PHASED_SECONDS_FLAT(listener(GrandEntranceListener.SECONDS_KEY, GrandEntranceListener.class, GrandEntranceListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            float topSpeed = context.magnitudeOf(GRAND_ENTRANCE_TOP_SPEED_FLAT);
            if (topSpeed <= 0f) {
                return EffectText.templated(this, magnitude);
            }
            return EffectText.msg(this, "topSpeed").arg("value", magnitude).arg("speed", topSpeed).styled();
        }
    },
    GRAND_ENTRANCE_TOP_SPEED_FLAT(listener(GrandEntranceListener.TOP_SPEED_KEY, GrandEntranceListener.class, GrandEntranceListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(GRAND_ENTRANCE_PHASED_SECONDS_FLAT);
        }
    },
    PHASE_ENTRY_AFTERIMAGE_SECONDS_FLAT(listener(PhantomWakeListener.SECONDS_KEY, PhantomWakeListener.class, PhantomWakeListener::new)),
    PHASE_AFTERIMAGE_FADE_EMP_FLAT(listener(PhantomWakeListener.FADE_EMP_KEY, PhantomWakeListener.class, PhantomWakeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", PhaseAfterimage.FADE_BURST_RANGE).styled();
        }
    },
    PHASE_ANCHOR_EMERGENCY_DIVE {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            stats.getDynamic().getMod(PhaseAnchorDiveListener.CR_PENALTY_KEY).modifyFlat(modId, magnitude);
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            SkillEffectSupport.ensureListener(ship, PhaseAnchorDiveListener.class, s -> new PhaseAnchorDiveListener(s, modId));
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return ship.allowsPhaseNodes() ? null : Translation.text("node.block.phaseHull");
        }
    };

    private static boolean isBoostedByPhase(ShipAPI ship) {
        ShipSystemAPI phaseCloak = PhaseCloak.of(ship);
        return ship.isPhased() && (phaseCloak == null || !phaseCloak.isChargedown());
    }

    private final EffectBacking backing;

    PhaseSkillEffect() {
        this(null);
    }

    PhaseSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }
}
