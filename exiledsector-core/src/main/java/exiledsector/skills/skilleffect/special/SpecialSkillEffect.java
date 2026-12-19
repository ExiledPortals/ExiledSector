package exiledsector.skills.skilleffect.special;

import exiledsector.i18n.StyledText;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.NotableEffectScaling;
import exiledsector.skills.SocketedItem;
import exiledsector.skills.SocketedItemScaling;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.readiness.ReadinessSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.weapon.ScopedWeaponEffect;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

import java.util.List;

import static exiledsector.skills.skilleffect.Backings.flagListener;
import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.multiplierListener;

public enum SpecialSkillEffect implements BackedSkillEffect {

    EXPLODE_ON_DEATH(listener(DeathExplosionListener.FUEL_DAMAGE_PERCENT_KEY, DeathExplosionListener.class, DeathExplosionListener::new)),
    EXPLODE_ON_DEATH_AREA_PERCENT(listener(DeathExplosionListener.AREA_PERCENT_KEY, DeathExplosionListener.class, DeathExplosionListener::new)),
    DEATH_ON_COLLISION(listener(CollisionDeathListener.class, CollisionDeathListener::new)),
    DEATH_ON_COLLISION_WITH_LARGE_ENEMY(flagListener(CollisionDeathListener.LARGE_ENEMIES_ONLY_KEY, CollisionDeathListener.class,
            CollisionDeathListener::new)),
    RAM_BIGGEST_ENEMY(listener(RamPilotListener.class, RamPilotListener::new)),
    NO_RETREAT(listener(NoRetreatListener.class, NoRetreatListener::new)),
    HEARTLESS_ON_NEARBY_DESTRUCTION_RANGE_FLAT(listener(NearbyDestructionHeartless.RANGE_KEY,
            NearbyDestructionHeartless.class, NearbyDestructionHeartless::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("stacks", HeartlessStacks.DEFAULT_MAX_STACKS).styled();
        }
    },
    HEARTLESS_MAX_STACKS_FLAT(listener(HeartlessStacks.MAX_STACKS_KEY, HeartlessStacks.class, HeartlessStacks::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    HEARTLESS_ARMOR_RESTORE_PERCENT(listener(HeartlessStacks.ARMOR_RESTORE_PERCENT_KEY, HeartlessStacks.class, HeartlessStacks::new)),
    HEARTLESS_ARMOR_MULT_PER_STACK(multiplierListener(HeartlessStacks.ARMOR_PERCENT_PER_STACK_KEY, HeartlessStacks.class, HeartlessStacks::new)),
    HEARTLESS_MOBILITY_PENALTY_PERCENT_PER_STACK(listener(HeartlessStacks.MOBILITY_PENALTY_PERCENT_PER_STACK_KEY,
            HeartlessStacks.class, HeartlessStacks::new)),
    HEARTLESS_FLUX_DISSIPATION_PERCENT_PER_STACK(listener(HeartlessStacks.FLUX_DISSIPATION_PERCENT_PER_STACK_KEY,
            HeartlessStacks.class, HeartlessStacks::new)),
    HEARTLESS_RADIATION_EMP_FLAT(listener(HeartlessStacks.RADIATION_EMP_KEY, HeartlessStacks.class, HeartlessStacks::new)),
    HEARTLESS_CREW_DEATH_CHANCE_PERCENT_PER_STACK(listener(LiveMunitionsListener.CREW_DEATH_CHANCE_PERCENT_PER_STACK_KEY,
            LiveMunitionsListener.class, LiveMunitionsListener::new)),
    HEARTLESS_MISSILE_DAMAGE_PERCENT_PER_STACK(listener(LiveMunitionsListener.MISSILE_DAMAGE_PERCENT_PER_STACK_KEY,
            LiveMunitionsListener.class, LiveMunitionsListener::new)),
    HEARTLESS_MISSILE_SPEED_PERCENT_PER_STACK(listener(LiveMunitionsListener.MISSILE_SPEED_PERCENT_PER_STACK_KEY,
            LiveMunitionsListener.class, LiveMunitionsListener::new)),
    BORROWED_GRACE_MAX_STACKS_FLAT(listener(BorrowedGraceListener.MAX_STACKS_KEY, BorrowedGraceListener.class, BorrowedGraceListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return BorrowedGraceListener.describe(this, magnitude, BorrowedGraceListener.DAMAGE_PER_STACK);
        }
    },
    BORROWED_GRACE_SLOW_MAX_STACKS_FLAT(listener(BorrowedGraceListener.SLOW_MAX_STACKS_KEY, BorrowedGraceListener.class,
            BorrowedGraceListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return BorrowedGraceListener.describe(this, magnitude, BorrowedGraceListener.SLOW_DAMAGE_PER_STACK);
        }
    },
    SERAPH_HUNTING_HEAL_PERCENT(listener(SeraphHuntingListener.HEAL_PERCENT_KEY, SeraphHuntingListener.class, SeraphHuntingListener::new)),
    SERAPH_HUNTING_HEAL_CAP_PERCENT(listener(SeraphHuntingListener.HEAL_CAP_PERCENT_KEY, SeraphHuntingListener.class, SeraphHuntingListener::new)),
    SERAPH_HUNTING_DAMAGE_BONUS_PERCENT(listener(SeraphHuntingListener.DAMAGE_BONUS_PERCENT_KEY, SeraphHuntingListener.class, SeraphHuntingListener::new)),
    SERAPH_HUNTING_FULL_BONUS_DAMAGE_FLAT(listener(SeraphHuntingListener.FULL_BONUS_DAMAGE_KEY, SeraphHuntingListener.class, SeraphHuntingListener::new)),
    MAKESHIFT_CYBERWARFARE_SUITE(flagListener(IntrusionListener.MAKESHIFT_SUITE_KEY, IntrusionListener.class, IntrusionListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("seconds", IntrusionHack.COOLDOWN_SECONDS).arg("range", IntrusionHack.BASE_RANGE).styled();
        }
    },
    INTRUSION_CHAIN_TARGETS_FLAT(listener(IntrusionListener.CHAIN_TARGETS_KEY, IntrusionListener.class, IntrusionListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude)
                    .arg("share", IntrusionListener.CHAIN_RANGE_SHARE * 100f).styled();
        }
    },
    INTRUSION_TURN_TOWARD_SECONDS_FLAT(listener(IntrusionListener.TURN_TOWARD_SECONDS_KEY, IntrusionListener.class, IntrusionListener::new)),
    INTRUSION_KILL_RESET(flagListener(IntrusionListener.KILL_RESET_KEY, IntrusionListener.class, IntrusionListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("seconds", IntrusionListener.KILL_RESET_WINDOW_SECONDS).styled();
        }
    },
    INTRUSION_STRENGTH_PERCENT(listener(IntrusionListener.STRENGTH_PERCENT_KEY, IntrusionListener.class, IntrusionListener::new)),
    INTRUSION_COOLDOWN_PERCENT(listener(IntrusionListener.COOLDOWN_PERCENT_KEY, IntrusionListener.class, IntrusionListener::new)),
    INTRUSION_RANGE_PERCENT(listener(IntrusionListener.RANGE_PERCENT_KEY, IntrusionListener.class, IntrusionListener::new)),
    INTRUSION_HARD_FLUX_PERCENT(listener(IntrusionListener.HARD_FLUX_PERCENT_KEY, IntrusionListener.class, IntrusionListener::new)),
    SACRIFICE_RESTORE_PERCENT(listener(SacrificeListener.RESTORE_PERCENT_KEY, SacrificeListener.class, SacrificeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return StyledText.join(StyledText.of("\n"), List.of(EffectText.msg(this).styled(),
                    EffectText.msg(this, "bullet").arg("value", magnitude).arg("range", SacrificeListener.RANGE).styled()));
        }
    },
    SACRIFICE_DAMAGE_TAKEN_MULT(multiplierListener(SacrificeListener.DAMAGE_TAKEN_PERCENT_KEY, SacrificeListener.class, SacrificeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("seconds", SacrificeListener.WARD_SECONDS).styled();
        }
    },
    STEADY_AI(flagListener(SteadyAiListener.FLAG_KEY, SteadyAiListener.class, SteadyAiListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).styled();
        }
    },
    LOW_TECH_AFFINITY_FLAT(new AffinityTally()),
    HIGH_TECH_AFFINITY_FLAT(new AffinityTally()),
    MIDLINE_AFFINITY_FLAT(new AffinityTally()),
    LOW_TECH_AFFINITY_PERCENT(new AffinityTally()),
    HIGH_TECH_AFFINITY_PERCENT(new AffinityTally()),
    MIDLINE_AFFINITY_PERCENT(new AffinityTally()),
    BALLISTIC_WEAPON_DAMAGE_PERCENT_PER_LOW_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.LOW_TECH, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.BALLISTIC, StatMode.PERCENT))),
    ENERGY_WEAPON_DAMAGE_PERCENT_PER_LOW_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.LOW_TECH, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.ENERGY, StatMode.PERCENT))),
    MISSILE_WEAPON_DAMAGE_PERCENT_PER_LOW_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.LOW_TECH, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.MISSILE, StatMode.PERCENT))),
    ENERGY_WEAPON_DAMAGE_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.ENERGY, StatMode.PERCENT))),
    MISSILE_WEAPON_DAMAGE_PERCENT_PER_MIDLINE_AFFINITY(new AffinityScaling(AffinityScaling.Filter.MIDLINE, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.MISSILE, StatMode.PERCENT))),
    HULL_DAMAGE_TAKEN_PERCENT_PER_LOW_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.LOW_TECH, AffinityScaling.LARGE_STEP,
            DefenseSkillEffect.HULL_DAMAGE_TAKEN_PERCENT)),
    WEAPON_RATE_OF_FIRE_PERCENT_PER_MIDLINE_AFFINITY(new AffinityScaling(AffinityScaling.Filter.MIDLINE, AffinityScaling.LARGE_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.RATE_OF_FIRE, WeaponScope.ALL, StatMode.PERCENT))),
    SHIELD_PIERCE_CHANCE_PERCENT_PER_MIDLINE_AFFINITY(new AffinityScaling(AffinityScaling.Filter.MIDLINE, AffinityScaling.LARGE_STEP,
            ShieldSkillEffect.SHIELD_PIERCE_CHANCE_PERCENT)),
    FLUX_RESERVATION_EFFICIENCY_PERCENT_PER_MIDLINE_AFFINITY(new AffinityScaling(AffinityScaling.Filter.MIDLINE, AffinityScaling.SMALL_STEP,
            AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT)),
    NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT_PER_MIDLINE_AFFINITY(new AffinityScaling(AffinityScaling.Filter.MIDLINE, AffinityScaling.SMALL_STEP,
            WeaponSkillEffect.NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT)),
    ARMOR_PERCENT_PER_LOW_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.LOW_TECH, AffinityScaling.LARGE_STEP, DefenseSkillEffect.ARMOR_PERCENT)),
    ARMOR_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.LARGE_STEP, DefenseSkillEffect.ARMOR_PERCENT)),
    PHASE_CLOAK_ACTIVATION_COST_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.SMALL_STEP,
            PhaseSkillEffect.PHASE_CLOAK_ACTIVATION_COST_PERCENT)),
    PHASE_CLOAK_UPKEEP_COST_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.SMALL_STEP,
            PhaseSkillEffect.PHASE_CLOAK_UPKEEP_COST_PERCENT)),
    WEAPON_RANGE_PERCENT_PER_AFFINITY(new AffinityScaling(AffinityScaling.Filter.ALL, AffinityScaling.LARGE_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.RANGE, WeaponScope.ALL, StatMode.PERCENT))),
    WEAPON_RANGE_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.WEAPON_RANGE_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.RANGE, WeaponScope.ALL, StatMode.PERCENT))),
    WEAPON_AUTOFIRE_ACCURACY_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.SMALL_STEP,
            ScopedWeaponEffect.find(WeaponStatFamily.AUTOFIRE_ACCURACY, WeaponScope.ALL, StatMode.PERCENT))),
    FIGHTER_WEAPON_DAMAGE_PERCENT_PER_AFFINITY(new AffinityScaling(AffinityScaling.Filter.ALL, AffinityScaling.LARGE_STEP,
            FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT)),
    FIGHTER_DAMAGE_TAKEN_MULT_PER_AFFINITY(new AffinityScaling(AffinityScaling.Filter.ALL, AffinityScaling.LARGEST_STEP,
            FighterSkillEffect.FIGHTER_DAMAGE_TAKEN_MULT)),
    NAV_RATING_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.NAV_RATING_STEP,
            BattleSkillEffect.NAV_RATING)),
    ADAPTIVE_DAMAGE_TYPE_CHANCE_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.SMALL_STEP,
            OnHitSkillEffect.ADAPTIVE_DAMAGE_TYPE_CHANCE_PERCENT)),
    TIMEFLOW_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.VERY_LARGE_STEP,
            MovementSkillEffect.TIMEFLOW_PERCENT)),
    PEAK_CR_DURATION_PERCENT_PER_HIGH_TECH_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGH_TECH, AffinityScaling.VERY_LARGE_STEP,
            ReadinessSkillEffect.PEAK_CR_DURATION_PERCENT)),
    WEAPON_DAMAGE_PERCENT_WHILE_AFFINITIES_EQUAL(AffinityScaling.whileAllEqual(
            ScopedWeaponEffect.find(WeaponStatFamily.DAMAGE, WeaponScope.ALL, StatMode.PERCENT))),
    AFFINITY_EQUALITY_TOLERANCE_FLAT(new AffinityTally()) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    FRAGMENT_SWARM_SIZE_PERCENT_PER_AFFINITY(new AffinityScaling(AffinityScaling.Filter.ALL, AffinityScaling.SMALL_STEP,
            ShipSystemSkillEffect.FRAGMENT_SWARM_SIZE_PERCENT)),
    FRAGMENT_REPLACEMENT_RATE_PERCENT_PER_AFFINITY(new AffinityScaling(AffinityScaling.Filter.ALL, AffinityScaling.SMALL_STEP,
            ShipSystemSkillEffect.FRAGMENT_REPLACEMENT_RATE_PERCENT)),
    MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT_PER_HIGHEST_AFFINITY(new AffinityScaling(AffinityScaling.Filter.HIGHEST, AffinityScaling.SMALL_STEP,
            OnHitSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return OnHitSkillEffect.describeRiftSeries(EffectText.msg(this).arg("value", magnitude).arg("step", affinityScaling().stepSize()),
                    context);
        }
    },
    HIGHEST_AFFINITY_FLAT_PER_S_MOD(new AffinityTally()),
    LOWEST_AFFINITY_AS_HIGHEST(new AffinityTally()) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).styled();
        }
    },
    LOW_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE(new AffinityTally()),
    HIGH_TECH_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE(new AffinityTally()),
    MIDLINE_AFFINITY_FLAT_PER_EMPTY_SHELL_NODE(new AffinityTally()),
    RADIUS_SMALL_NODE_EFFECT_PERCENT(new RadiusRule()),
    RADIUS_NODES_ALLOCATE_UNCONNECTED(new RadiusRule()),
    RADIUS_NOTABLES_COPY_OUTSIDE_NOTABLES(new RadiusRule()),
    AFFINITY_EXCHANGE_TO_LOW_TECH_PERCENT(new AffinityTally()) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    AFFINITY_EXCHANGE_TO_HIGH_TECH_PERCENT(new AffinityTally()) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    AFFINITY_EXCHANGE_TO_MIDLINE_PERCENT(new AffinityTally()) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    SOCKETED_HULL_ITEM_EFFECT_PERCENT(new SocketedItemScaling(SocketedItemScaling.Scope.ALL, SocketedItem.Category.SECTION_ITEM)),
    TARGETED_HULL_ITEM_EFFECT_PERCENT(new SocketedItemScaling(SocketedItemScaling.Scope.TARGETED, SocketedItem.Category.SECTION_ITEM)),
    SOCKETED_HULL_ITEM_DRAWBACK_EFFECT_PERCENT(new SocketedItemScaling(SocketedItemScaling.Scope.DRAWBACKS, SocketedItem.Category.SECTION_ITEM)),
    SOCKETED_SUBROUTINE_EFFECT_PERCENT(new SocketedItemScaling(SocketedItemScaling.Scope.ALL, SocketedItem.Category.SUBROUTINE)),
    SOCKETED_SUBROUTINE_DRAWBACK_EFFECT_PERCENT(new SocketedItemScaling(SocketedItemScaling.Scope.DRAWBACKS, SocketedItem.Category.SUBROUTINE)),
    CHOSEN_NOTABLES_EFFECT_PERCENT(new NotableEffectScaling(3));

    private final EffectBacking backing;

    SpecialSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }
}
