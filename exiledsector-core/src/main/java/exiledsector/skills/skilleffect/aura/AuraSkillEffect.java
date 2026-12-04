package exiledsector.skills.skilleffect.aura;

import exiledsector.i18n.Message;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.weapon.PirateFrenzy;

import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.flag;
import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.magnitudeOnly;

public enum AuraSkillEffect implements BackedSkillEffect {

    ENTROPY_PROJECTOR_ARCS_FLAT(listener(EntropyProjectorListener.ARC_COUNT_KEY, EntropyProjectorListener.class, EntropyProjectorListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude)
                    .arg("seconds", EntropyProjectorListener.CHARGE_SECONDS).arg("range", auraRange(EntropyProjectorListener.BASE_RANGE, context))
                    .arg("energy", EntropyProjectorListener.ENERGY_DAMAGE).arg("emp", EntropyProjectorListener.EMP_DAMAGE).styled(), context);
        }
    },
    ENTROPY_PROJECTOR_CHAIN_CHANCE_PERCENT(listener(EntropyProjectorListener.CHAIN_CHANCE_KEY, EntropyProjectorListener.class,
            EntropyProjectorListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", EntropyProjectorListener.BASE_RANGE).styled();
        }
    },
    ESCORT_MANEUVER_BONUS_PERCENT(listener(EscortListener.MANEUVER_BONUS_KEY, EscortListener.class, EscortListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return escortDescription(this, magnitude);
        }
    },
    ESCORT_SPEED_BONUS_PERCENT(listener(EscortListener.SPEED_BONUS_KEY, EscortListener.class, EscortListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return escortDescription(this, magnitude);
        }
    },
    ESCORT_WEAPON_RANGE_BONUS_PERCENT(listener(EscortListener.WEAPON_RANGE_BONUS_KEY, EscortListener.class, EscortListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return escortDescription(this, magnitude);
        }
    },
    ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_PERCENT(listener(EscortListener.DAMAGE_TAKEN_KEY, EscortListener.class, EscortListener::new)) {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public StyledText description(float magnitude) {
            return escortDescription(this, -magnitude);
        }
    },
    TOP_SPEED_PERCENT_PER_NEARBY_ALLY(listener(FormationSpeedListener.SPEED_PERCENT_PER_ALLY_KEY, FormationSpeedListener.class,
            FormationSpeedListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", FormationSpeedListener.RANGE)
                    .arg("max", FormationSpeedListener.MAX_SPEED_PERCENT).styled();
        }
    },
    TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT(listener(TerrifyingPresenceListener.ACCURACY_PENALTY_PERCENT_KEY,
            TerrifyingPresenceListener.class, TerrifyingPresenceListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            float rangeIncreasePercent = context.magnitudeOf(TERRIFYING_PRESENCE_RANGE_PERCENT) + context.magnitudeOf(AURA_AREA_OF_EFFECT_PERCENT);
            float range = TerrifyingPresenceListener.range(context.magnitudeOf(AURA_AREA_OF_EFFECT_FLAT), rangeIncreasePercent);
            return withReservation(this, EffectText.msg(this).arg("range", Math.round(range))
                    .arg("value", AuraHullScale.values(magnitude)).styled(), context);
        }
    },
    TERRIFYING_PRESENCE_RANGE_PERCENT(listener(TerrifyingPresenceListener.RANGE_PERCENT_KEY,
            TerrifyingPresenceListener.class, TerrifyingPresenceListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }

        @Override
        public Set<SkillEffect> refines() {
            return Set.of(TERRIFYING_PRESENCE_ACCURACY_PENALTY_PERCENT);
        }
    },
    GRAVITY_DRAG_TIMEFLOW_MULT(listener(GravityDragListener.TIMEFLOW_PERCENT_KEY, GravityDragListener.class, GravityDragListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(GravityDragField.RANGE, context))
                    .arg("phased", AuraHullScale.values(magnitude * GravityDragListener.PHASED_MULT)).arg("cap", GravityDragField.MAX_TOTAL_REDUCTION_PERCENT).styled(),
                    context);
        }
    },
    GRAVITY_DRAG_PHASED_TIMEFLOW_MULT(listener(GravityDragListener.PHASED_TIMEFLOW_PERCENT_KEY, GravityDragListener.class,
            GravityDragListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(GravityDragField.RANGE, context))
                    .arg("cap", GravityDragField.MAX_TOTAL_REDUCTION_PERCENT).styled(), context);
        }
    },
    SMALLER_ALLY_DAMAGE_TAKEN_MULT(listener(AuxiliaryScreenListener.DAMAGE_TAKEN_PERCENT_KEY, AuxiliaryScreenListener.class,
            AuxiliaryScreenListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            float range = AuxiliaryScreenListener.range(context.magnitudeOf(SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT) + context.magnitudeOf(AURA_AREA_OF_EFFECT_FLAT),
                    context.magnitudeOf(AURA_AREA_OF_EFFECT_PERCENT));
            return withReservation(this, EffectText.msg(this).arg("value", magnitude).arg("range", Math.round(range)).styled(), context);
        }
    },
    SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT(listener(AuxiliaryScreenListener.RANGE_FLAT_KEY, AuxiliaryScreenListener.class,
            AuxiliaryScreenListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(SMALLER_ALLY_DAMAGE_TAKEN_MULT);
        }
    },
    MALFUNCTION_AURA_PERCENT(listener(MalfunctionAuraListener.MALFUNCTION_PERCENT_KEY, MalfunctionAuraListener.class, MalfunctionAuraListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(MalfunctionAuraField.RANGE, context)).styled(),
                    context);
        }
    },
    DISABLED_ENEMY_DAMAGE_TAKEN_PERCENT(listener(DisabledEnemyDamageListener.DAMAGE_TAKEN_PERCENT_KEY, DisabledEnemyDamageListener.class,
            DisabledEnemyDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude))
                    .arg("range", auraRange(DisabledEnemyDamageField.RANGE, context)).styled(), context);
        }
    },
    RATE_OF_FIRE_AURA_MULT(listener(RateOfFireAuraListener.RATE_OF_FIRE_PERCENT_KEY, RateOfFireAuraListener.class,
            RateOfFireAuraListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(RateOfFireAuraField.RANGE, context)).styled(),
                    context);
        }
    },
    ALLY_SHIELD_AND_PHASE_UPKEEP_PERCENT(listener(HarmonicTuningListener.UPKEEP_PERCENT_KEY, HarmonicTuningListener.class,
            HarmonicTuningListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).styled(), context);
        }
    },
    ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD(listener(DModAuraListener.ARMOR_PERCENT_PER_DMOD_KEY, DModAuraListener.class,
            DModAuraListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return dModAuraDescription(this, magnitude, context);
        }
    },
    ALLY_TOP_SPEED_PERCENT_PER_DMOD(listener(DModAuraListener.TOP_SPEED_PERCENT_PER_DMOD_KEY, DModAuraListener.class,
            DModAuraListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return dModAuraDescription(this, magnitude, context);
        }
    },
    REPAIR_COORDINATOR_ARMOR_PERCENT(listener(RepairCoordinatorListener.ARMOR_REPAIR_PERCENT_KEY, RepairCoordinatorListener.class,
            RepairCoordinatorListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, EffectText.msg(this).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(RepairCoordinatorField.RANGE, context))
                    .arg("perShip", RepairCoordinatorField.MAX_REPAIR_PERCENT_PER_COORDINATOR)
                    .arg("limit", RepairCoordinatorField.MAX_REPAIR_PERCENT_OF_ARMOR).styled(), context);
        }
    },
    NEARBY_DESTRUCTION_REPLACEMENT_RATE_PERCENT(listener(WreckReclaimListener.RESTORE_PERCENT_KEY, WreckReclaimListener.class,
            WreckReclaimListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", WreckReclaimListener.RANGE).styled();
        }
    },
    NEARBY_DESTRUCTION_ARMOR_REPAIR_CAP_PERCENT(listener(WreckPlatingListener.REPAIR_CAP_PERCENT_KEY, WreckPlatingListener.class,
            WreckPlatingListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", WreckPlatingListener.RANGE)
                    .arg("percent", WreckPlatingListener.REPAIR_PERCENT_PER_WRECK).styled();
        }
    },
    PIRATE_FRENZY_ON_NEARBY_DESTRUCTION_RANGE_FLAT(listener(FrenzyOnNearbyDestructionListener.RANGE_KEY,
            FrenzyOnNearbyDestructionListener.class, FrenzyOnNearbyDestructionListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude).arg("seconds", PirateFrenzy.stackSeconds(context))
                    .arg("stacks", PirateFrenzy.MAX_STACKS).styled().append("\n").append(PirateFrenzy.describeStackBonuses());
        }
    },
    WEAPON_DAMAGE_AND_RATE_OF_FIRE_PERCENT_PER_NEARBY_ALLY_LOST(listener(RetaliatoryRoutinesListener.PERCENT_PER_STACK_KEY,
            RetaliatoryRoutinesListener.class, RetaliatoryRoutinesListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", RetaliatoryRoutinesListener.RANGE)
                    .arg("max", RetaliatoryRoutinesListener.MAX_STACKS).styled();
        }
    },
    CREW_STEAL_RANGE_FLAT(listener(CrewStealListener.RANGE_KEY, CrewStealListener.class, CrewStealListener::new)),
    CREW_STEAL_SKELETON_CREW_PERCENT(listener(CrewStealListener.SKELETON_CREW_PERCENT_KEY, CrewStealListener.class, CrewStealListener::new)),
    WEAPON_RANGE_PERCENT_PER_MESHED_ALLY(listener(PanopticMeshListener.RANGE_PERCENT_KEY, PanopticMeshListener.class, PanopticMeshListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", PanopticMeshListener.MAX_MESHED_SHIPS).styled();
        }
    },
    CR_LOSS_PER_SECOND_PERCENT_PER_MESHED_ALLY(listener(PanopticMeshListener.CR_LOSS_PERCENT_KEY, PanopticMeshListener.class,
            PanopticMeshListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", PanopticMeshListener.MAX_MESHED_SHIPS).styled();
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
    AURA_BALLISTIC_WEAPON_DAMAGE_PERCENT(sharedStat(SharedStat.BALLISTIC_WEAPON_DAMAGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_BALLISTIC_WEAPON_PROJECTILE_SPEED_PERCENT(sharedStat(SharedStat.BALLISTIC_WEAPON_PROJECTILE_SPEED)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_BEAM_WEAPON_DAMAGE_PERCENT(sharedStat(SharedStat.BEAM_WEAPON_DAMAGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_BEAM_WEAPON_HARD_FLUX_PERCENT(sharedStat(SharedStat.BEAM_WEAPON_HARD_FLUX)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED_PERCENT(sharedStat(SharedStat.NON_BEAM_ENERGY_WEAPON_PROJECTILE_SPEED)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_NON_BEAM_ENERGY_WEAPON_RANGE_PERCENT(sharedStat(SharedStat.NON_BEAM_ENERGY_WEAPON_RANGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_ENERGY_DAMAGE_TAKEN_PERCENT(sharedStat(SharedStat.ENERGY_DAMAGE_TAKEN)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_MISSILE_WEAPON_FLIGHT_MANEUVERABILITY_PERCENT(sharedStat(SharedStat.MISSILE_MANEUVERABILITY)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_MISSILE_WEAPON_HEALTH_PERCENT(sharedStat(SharedStat.MISSILE_HITPOINTS)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_FLUX_CAPACITY_PERCENT(sharedStat(SharedStat.FLUX_CAPACITY)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_FLUX_DISSIPATION_PERCENT(sharedStat(SharedStat.FLUX_DISSIPATION)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_ARMOR_DAMAGE_TAKEN_PERCENT(sharedStat(SharedStat.ARMOR_DAMAGE_TAKEN)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_HULL_DAMAGE_TAKEN_PERCENT(sharedStat(SharedStat.HULL_DAMAGE_TAKEN)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_TOP_SPEED_PERCENT(sharedStat(SharedStat.TOP_SPEED)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_MANEUVERABILITY_PERCENT(sharedStat(SharedStat.MANEUVERABILITY)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_PHASE_CLOAK_ACTIVATION_COST_PERCENT(sharedStat(SharedStat.PHASE_CLOAK_ACTIVATION_COST)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_PHASE_CLOAK_UPKEEP_COST_PERCENT(sharedStat(SharedStat.PHASE_CLOAK_UPKEEP_COST)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_ADDED_HIGH_EXPLOSIVE_DAMAGE_FLAT(sharedStat(SharedStat.ADDED_HIGH_EXPLOSIVE_DAMAGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, addedDamage(EffectText.msg(this), magnitude).styled(), context);
        }
    },
    AURA_ADDED_KINETIC_DAMAGE_FLAT(sharedStat(SharedStat.ADDED_KINETIC_DAMAGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return withReservation(this, addedDamage(EffectText.msg(this), magnitude)
                    .arg("low", AuraHitDamageListener.KINETIC_LOW_PER_SECOND).styled(), context);
        }
    },
    AURA_EXTRA_FRAGMENTATION_DAMAGE_PERCENT(sharedStat(SharedStat.EXTRA_FRAGMENTATION_DAMAGE)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return sharedStatDescription(this, magnitude, context);
        }
    },
    AURA_EFFECT_PERCENT(magnitudeOnly(AuraSourceListener.AURA_EFFECT_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    AURA_AREA_OF_EFFECT_PERCENT(magnitudeOnly(AuraSourceListener.AURA_AREA_OF_EFFECT_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    AURA_AREA_OF_EFFECT_FLAT(magnitudeOnly(AuraSourceListener.AURA_AREA_OF_EFFECT_FLAT_KEY)),
    FLUX_RESERVATION_EFFICIENCY_PERCENT(magnitudeOnly(FluxReservation.EFFICIENCY_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    AURAS_RESERVE_FRAGMENTS(flag(FluxReservation.FRAGMENTS_KEY));

    static final String FLUX_RESERVED_KEY = "aura.fluxReserved";

    private static float auraRange(float baseRange, DescribeContext context) {
        return Math.round(AuraSourceListener.scaledAuraRange(baseRange, context.magnitudeOf(AURA_AREA_OF_EFFECT_FLAT),
                context.magnitudeOf(AURA_AREA_OF_EFFECT_PERCENT)));
    }

    private static EffectBacking sharedStat(SharedStat stat) {
        return listener(stat.magnitudeKey(), SharedStatAuraListener.class, SharedStatAuraListener::new);
    }

    private static StyledText sharedStatDescription(AuraSkillEffect effect, float magnitude, DescribeContext context) {
        return withReservation(effect, EffectText.msg(effect).arg("value", AuraHullScale.values(magnitude)).styled(), context);
    }

    private static Message addedDamage(Message message, float magnitude) {
        return message.arg("value", AuraHullScale.values(magnitude));
    }

    private static StyledText dModAuraDescription(AuraSkillEffect effect, float magnitude, DescribeContext context) {
        return withReservation(effect, EffectText.msg(effect).arg("value", AuraHullScale.values(magnitude)).arg("range", auraRange(DModAuraField.RANGE, context))
                .arg("max", SkillEffectSupport.MAX_COUNTED_DMODS).styled(), context);
    }

    private static StyledText withReservation(AuraSkillEffect effect, StyledText description, DescribeContext context) {
        Aura aura = Aura.withMainEffect(effect);
        if (aura == null || !aura.reservationShownOn(effect, context)) {
            return description;
        }
        float reservedPercent = FluxReservation.share(AuraReservations.percentOf(aura), context.magnitudeOf(FLUX_RESERVATION_EFFICIENCY_PERCENT));
        float shownPercent = Math.round(reservedPercent * 10f) / 10f;
        return shownPercent <= 0f ? description
                : description.append("\n").append(Translation.msg(FLUX_RESERVED_KEY).arg("value", shownPercent).styled());
    }

    private static StyledText escortDescription(AuraSkillEffect effect, float magnitude) {
        return EffectText.msg(effect).arg("range", EscortListener.ESCORT_RANGE).arg("fade", EscortListener.PROXIMITY_FADE_DISTANCE)
                .arg("value", magnitude).styled();
    }

    private final EffectBacking backing;

    AuraSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }
}
