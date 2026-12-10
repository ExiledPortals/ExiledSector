package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.combat.dweller.AssayingRiftEffect;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.CombatGate;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.skilleffect.ArcDischarge;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ConditionalStatEffect;
import exiledsector.skills.skilleffect.ConditionalTemplatedStat;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.GatedStatEffect;
import exiledsector.skills.skilleffect.PerDModMultEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.weapon.CriticalHitStatEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.reductionListener;
import static exiledsector.skills.skilleffect.Backings.multiplierListener;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.all;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicMod;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;
import static exiledsector.skills.skilleffect.StatTarget.stat;

public enum DefenseSkillEffect implements BackedSkillEffect {

    HULL_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getHullBonus), StatNames.HULL_POINTS, false)),
    HULL_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getHullBonus), StatNames.HULL_POINTS, false)),
    HULL_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getHullBonus), StatNames.HULL_POINTS, false)),
    ARMOR_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getArmorBonus), "stat.armor", false)),
    SHIP_RECOVERY_CHANCE_BONUS {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            stats.getDynamic().getMod(Stats.INDIVIDUAL_SHIP_RECOVERY_MOD).modifyFlat(modId, magnitude);
        }

        @Override
        public boolean appliesToNpcShips() {
            return false;
        }
    },
    RECOVERED_HULL_AND_CR_FLAT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float minimum = magnitude * 0.01f;
            float maximum = (magnitude + RecoveredCondition.SPREAD) * 0.01f;
            stats.getDynamic().getMod(RecoveredCondition.HULL_MIN).modifyFlat(modId, minimum);
            stats.getDynamic().getMod(RecoveredCondition.HULL_MAX).modifyFlat(modId, maximum);
            stats.getDynamic().getMod(RecoveredCondition.CR_MIN).modifyFlat(modId, minimum);
            stats.getDynamic().getMod(RecoveredCondition.CR_MAX).modifyFlat(modId, maximum);
        }

        @Override
        public boolean appliesToNpcShips() {
            return false;
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("min", magnitude).arg("max", magnitude + RecoveredCondition.SPREAD).styled();
        }
    },
    BREAK_PROBABILITY_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getBreakProb), "stat.breakApartChance", true)),
    ARMOR_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getArmorBonus), "stat.armor", false)),
    ARMOR_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getArmorBonus), "stat.armor", false)),
    MIN_ARMOR_FRACTION_MULT(statEffect(MULT, liveStat(MutableShipStatsAPI::getMinArmorFraction), "stat.minimumArmor", false)),
    HULLFOAM_HULL_REGEN_PERCENT(listener(HullfoamListener.REGEN_PERCENT_KEY, HullfoamListener.class, HullfoamListener::new)),
    HULLFOAM_POOL_PERCENT(listener(HullfoamListener.POOL_PERCENT_KEY, HullfoamListener.class, HullfoamListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("floor", 100f - HullfoamListener.EMPTY_POOL_HULL_LEVEL_PERCENT).styled();
        }
    },
    ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD(new PerDModMultEffect(liveStat(MutableShipStatsAPI::getArmorDamageTakenMult),
            "stat.armorDamageTakenPerDMod", true)),
    HULL_DAMAGE_TAKEN_MULT_PER_DMOD(new PerDModMultEffect(liveStat(MutableShipStatsAPI::getHullDamageTakenMult),
            "stat.hullDamageTakenPerDMod", true)),
    ARMOR_FLAT_FOR_LOW_BASE_ARMOR {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            ShipVariantAPI variant = stats.getVariant();
            ShipHullSpecAPI hull = variant == null ? null : variant.getHullSpec();
            if (hull == null || hull.isPhase()) {
                return;
            }
            float bonus = LowBaseArmorBonus.bonus(variant.getHullSize(), hull.getArmorRating());
            stats.getArmorBonus().modifyFlat(modId, bonus * magnitude);
        }

        @Override
        public String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
            return LowBaseArmorBonus.fits(ship.hullSize(), ship.phaseHull(), ship.baseArmor()) ? null : Translation.text("node.block.lowBaseArmor");
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this)
                    .arg("most", LowBaseArmorBonus.mostByHullSize(magnitude))
                    .arg("least", LowBaseArmorBonus.leastByHullSize(magnitude))
                    .arg("cutoff", LowBaseArmorBonus.cutoffByHullSize())
                    .styled();
        }

        @Override
        public StyledText description(float magnitude, ShipAPI.HullSize hullSize) {
            if (!LowBaseArmorBonus.covers(hullSize)) {
                return description(magnitude);
            }
            return EffectText.msg(this, "hullSize")
                    .arg("most", LowBaseArmorBonus.most(hullSize, magnitude))
                    .arg("least", LowBaseArmorBonus.least(hullSize, magnitude))
                    .arg("cutoff", LowBaseArmorBonus.cutoff(hullSize))
                    .styled();
        }
    },
    DMOD_EFFECT_MULT {
        @Override
        public StatMode statMode() {
            return StatMode.MULT;
        }

        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            SkillEffectSupport.applyDModEffectMult(stats, modId, magnitude);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.MULT.describeStat(magnitude, "stat.negativeEffectsFromDMods");
        }
    },
    DMOD_EFFECT_MULT_PER_DMOD(new PerDModMultEffect(SkillEffectSupport::applyDModEffectMult, "stat.negativeEffectsFromDModsPerDMod", true, false)),
    DMOD_ACQUIRE_CHANCE_MULT(statEffect(MULT, dynamicMod(Stats.DMOD_ACQUIRE_PROB_MOD), "stat.dModAcquireChance", true)),
    COMBAT_DMOD_EFFECT_MULT_PER_DMOD(new PerDModMultEffect(SkillEffectSupport::applyNonLogisticsDModEffectMult,
            "stat.combatDModEffects", true, false)),
    LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD(new PerDModMultEffect(SkillEffectSupport::applyLogisticsDModEffectMult,
            "stat.logisticsDModEffects", true, false)),
    ENGINE_DURABILITY_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getEngineHealthBonus), "stat.engineDurability", false)),
    REPAIR_TIME_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getCombatWeaponRepairTimeMult),
            liveStat(MutableShipStatsAPI::getCombatEngineRepairTimeMult)),
            "stat.weaponAndEngineRepairTime", true)),
    REPAIR_TIME_MULT(statEffect(MULT, all(liveStat(MutableShipStatsAPI::getCombatWeaponRepairTimeMult),
            liveStat(MutableShipStatsAPI::getCombatEngineRepairTimeMult)),
            "stat.weaponAndEngineRepairTime", true)) {
        @Override
        public boolean invertsDescriptionColours() {
            return false;
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this, magnitude <= 0f ? "reduces" : "increases").arg("value", Math.abs(magnitude)).styled();
        }
    },
    EMP_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getEmpDamageTakenMult), "stat.empDamageTaken", true)),
    CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT(CriticalHitStatEffect.criticalTaken(PERCENT, CriticalHits.Stat.EXTRA_DAMAGE_TAKEN)),
    CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_MULT(CriticalHitStatEffect.criticalTaken(MULT, CriticalHits.Stat.EXTRA_DAMAGE_TAKEN)),
    EMP_DAMAGE_TAKEN_MULT(statEffect(MULT, liveStat(MutableShipStatsAPI::getEmpDamageTakenMult), "stat.empDamageTaken", true)),
    BEAM_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getBeamDamageTakenMult),
            liveStat(MutableShipStatsAPI::getBeamShieldDamageTakenMult)), "stat.beamDamageTaken", true)),
    BEAM_DAMAGE_TAKEN_MULT(statEffect(MULT, all(liveStat(MutableShipStatsAPI::getBeamDamageTakenMult),
            liveStat(MutableShipStatsAPI::getBeamShieldDamageTakenMult)), "stat.beamDamageTaken", true)),
    ENERGY_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getEnergyDamageTakenMult),
            liveStat(MutableShipStatsAPI::getEnergyShieldDamageTakenMult)),
            "stat.energyDamageTaken", true)),
    KINETIC_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getKineticDamageTakenMult),
            liveStat(MutableShipStatsAPI::getKineticShieldDamageTakenMult)),
            "stat.kineticDamageTaken", true)),
    HIGH_EXPLOSIVE_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getHighExplosiveDamageTakenMult),
            liveStat(MutableShipStatsAPI::getHighExplosiveShieldDamageTakenMult)),
            "stat.highExplosiveDamageTaken", true)),
    FRAGMENTATION_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, all(liveStat(MutableShipStatsAPI::getFragmentationDamageTakenMult),
            liveStat(MutableShipStatsAPI::getFragmentationShieldDamageTakenMult)),
            "stat.fragmentationDamageTaken", true)),
    KINETIC_ARMOR_HULL_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getKineticDamageTakenMult),
            "stat.kineticArmorHullDamageTaken", true)),
    HIGH_EXPLOSIVE_ARMOR_HULL_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getHighExplosiveDamageTakenMult),
            "stat.highExplosiveArmorHullDamageTaken", true)),
    ENERGY_ARMOR_HULL_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getEnergyDamageTakenMult),
            "stat.energyArmorHullDamageTaken", true)),
    FRAGMENTATION_ARMOR_HULL_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getFragmentationDamageTakenMult),
            "stat.fragmentationArmorHullDamageTaken", true)),
    DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, StatTarget.DAMAGE_TAKEN, "stat.damageTaken", true)),
    DAMAGE_TAKEN_WITHOUT_PHASE_CLOAK_MULT(GatedStatEffect.withoutPhaseCloak(MULT, StatTarget.DAMAGE_TAKEN, true)),
    HULL_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getHullDamageTakenMult), "stat.hullDamageTaken", true)),
    ARMOR_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getArmorDamageTakenMult), "stat.armorDamageTaken", true)),
    WEAPON_DAMAGE_TAKEN_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getWeaponDamageTakenMult), "stat.damageTakenByWeapons", true)),
    MISSILE_EJECTION_CHANCE_PERCENT(listener(MissileEjectionListener.CHANCE_PERCENT_KEY, MissileEjectionListener.class,
            MissileEjectionListener::new)),
    DAMAGE_TAKEN_PER_HIT_FROM_SAME_ATTACKER_MULT(reductionListener(FamiliarFoeListener.PERCENT_PER_HIT_KEY, FamiliarFoeListener.class,
            FamiliarFoeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", FamiliarFoeListener.MAX_REDUCTION_PERCENT).styled();
        }
    },
    AUTO_FLARES_PER_BURST_FLAT(listener(FlareBaysListener.FLARES_PER_BURST_KEY, FlareBaysListener.class, FlareBaysListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return autoFlareDescription(this, magnitude);
        }
    },
    AUTO_SEEKER_FLARES_PER_BURST_FLAT(listener(SeekerFlareListener.FLARES_PER_BURST_KEY, SeekerFlareListener.class, SeekerFlareListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return autoFlareDescription(this, magnitude);
        }
    },
    NANOFORGE_HULL_REGEN_PERCENT(listener(NanoforgeMendingListener.REGEN_PERCENT_KEY, NanoforgeMendingListener.class,
            NanoforgeMendingListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("seconds", NanoforgeMendingListener.UNDAMAGED_SECONDS).arg("value", magnitude)
                    .arg("limit", NanoforgeMendingListener.regenLimitPercentOfHull(context.magnitudeOf(NANOFORGE_HULL_REGEN_LIMIT_FLAT))).styled();
        }
    },
    NANOFORGE_HULL_REGEN_LIMIT_FLAT(listener(NanoforgeMendingListener.REGEN_LIMIT_BONUS_KEY, NanoforgeMendingListener.class,
            NanoforgeMendingListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("seconds", NanoforgeMendingListener.UNDAMAGED_SECONDS).styled();
        }

        @Override
        public Set<SkillEffect> refines() {
            return Set.of(NANOFORGE_HULL_REGEN_PERCENT);
        }
    },
    FIELD_REPAIR_HULL_REGEN_PERCENT(listener(FieldRepairNanitesListener.REGEN_PERCENT_KEY, FieldRepairNanitesListener.class,
            FieldRepairNanitesListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude).arg("cap", FieldRepairNanitesListener.MAX_HULL_PER_SECOND)
                    .arg("floor", FieldRepairNanitesListener.MIN_CR_PERCENT).arg("cost", FieldRepairNanitesListener.CR_LOST_PERCENT)
                    .arg("step", FieldRepairNanitesListener.hullPercentPerCrLost(context.magnitudeOf(FIELD_REPAIR_HULL_PER_CR_FLAT)))
                    .styled();
        }
    },
    FIELD_REPAIR_HULL_PER_CR_FLAT(listener(FieldRepairNanitesListener.HULL_PER_CR_BONUS_KEY, FieldRepairNanitesListener.class,
            FieldRepairNanitesListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("cost", FieldRepairNanitesListener.CR_LOST_PERCENT).styled();
        }

        @Override
        public Set<SkillEffect> refines() {
            return Set.of(FIELD_REPAIR_HULL_REGEN_PERCENT);
        }
    },
    ARMOR_ENERGIZER_EFFECTIVE_ARMOR_FLAT(listener(ArmorEnergizerListener.ARMOR_FLAT_KEY, ArmorEnergizerListener.class,
            ArmorEnergizerListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            List<StyledText> lines = new ArrayList<>();
            lines.add(ArmorEnergizerListener.MAX_CHARGE.withShipSizeArgs(EffectText.msg(this, "charge")).styled());
            lines.add(EffectText.msg(this).arg("value", magnitude).styled());
            float damageTakenPercent = context.magnitudeOf(ARMOR_ENERGIZER_DAMAGE_TAKEN_PERCENT);
            if (damageTakenPercent != 0f) {
                lines.add(EffectText.msg(ARMOR_ENERGIZER_DAMAGE_TAKEN_PERCENT, "bullet").arg("value", damageTakenPercent).styled());
            }
            lines.add(EffectText.msg(this, "drain").arg("decay", ArmorEnergizerListener.DECAY_PER_SECOND)
                    .arg("drain", ArmorEnergizerListener.HIT_DRAIN_PERCENT).styled());
            return StyledText.join(StyledText.of("\n"), lines);
        }
    },
    ARMOR_ENERGIZER_DAMAGE_TAKEN_PERCENT(listener(ArmorEnergizerListener.DAMAGE_TAKEN_PERCENT_KEY, ArmorEnergizerListener.class,
            ArmorEnergizerListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(ARMOR_ENERGIZER_EFFECTIVE_ARMOR_FLAT);
        }
    },
    UNHIT_ARMOR_REGEN_PERCENT(listener(UnhitArmorRegenListener.REGEN_PERCENT_KEY, UnhitArmorRegenListener.class,
            UnhitArmorRegenListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return unhitArmorRegenLine(magnitude, UnhitArmorRegenListener.DEPLOYMENT_CAP_PERCENT);
        }
    },
    UNHIT_ARMOR_REGEN_LOW_CAP_PERCENT(listener(UnhitArmorRegenListener.LOW_CAP_REGEN_PERCENT_KEY, UnhitArmorRegenListener.class,
            UnhitArmorRegenListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return unhitArmorRegenLine(magnitude, UnhitArmorRegenListener.LOW_DEPLOYMENT_CAP_PERCENT);
        }
    },
    SWARM_OVERFLOW_ARMOR_REPAIR_PERCENT(listener(SwarmOverflowRepairListener.REPAIR_PERCENT_KEY, SwarmOverflowRepairListener.class,
            SwarmOverflowRepairListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("cap", SwarmOverflowRepairListener.DEPLOYMENT_CAP_PERCENT).styled();
        }
    },
    HULL_DAMAGE_ALLY_REPAIR_PERCENT(listener(HullDamageAllyRepairListener.REPAIR_PERCENT_KEY, HullDamageAllyRepairListener.class,
            HullDamageAllyRepairListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", HullDamageAllyRepairListener.RANGE).styled();
        }
    },
    ARMOR_DAMAGE_EMP_ARCS_FLAT(listener(ArmorArcListener.ARC_COUNT_KEY, ArmorArcListener.class, ArmorArcListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return ArcDischarge.DAMAGE.withShipSizeArgs(EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude)
                    .arg("damage", ArmorArcListener.ARMOR_DAMAGE_PER_DISCHARGE).arg("range", ArcDischarge.RANGE)).styled();
        }
    },
    RISE_FROM_THE_ASHES_HULL_PERCENT(listener(RiseFromTheAshesListener.HULL_PERCENT_KEY, RiseFromTheAshesListener.class,
            RiseFromTheAshesListener::new)),
    RISE_FROM_THE_ASHES_ARMOR_RESTORE_PERCENT(listener(RiseFromTheAshesListener.ARMOR_RESTORE_PERCENT_KEY, RiseFromTheAshesListener.class,
            RiseFromTheAshesListener::new)),
    RISE_FROM_THE_ASHES_DAMAGE_TAKEN_MULT(multiplierListener(RiseFromTheAshesListener.DAMAGE_TAKEN_PERCENT_KEY, RiseFromTheAshesListener.class,
            RiseFromTheAshesListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("seconds", RiseFromTheAshesListener.DURATION_SECONDS).styled();
        }
    },
    TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_MULT(listener(TerminalDescentListener.HULL_DAMAGE_TAKEN_MULT_KEY, TerminalDescentListener.class,
            TerminalDescentListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.abs(magnitude))
                    .arg("enter", TerminalDescentListener.ENTER_BELOW_HULL_FRACTION * 100f)
                    .arg("leave", TerminalDescentListener.LEAVE_ABOVE_HULL_FRACTION * 100f).styled();
        }
    },
    TERMINAL_DESCENT_FLUX_DISSIPATION_PERCENT(listener(TerminalDescentListener.FLUX_DISSIPATION_PERCENT_KEY, TerminalDescentListener.class,
            TerminalDescentListener::new)),
    TERMINAL_DESCENT_SYSTEM_REGEN_PERCENT(listener(TerminalDescentListener.SYSTEM_REGEN_PERCENT_KEY, TerminalDescentListener.class,
            TerminalDescentListener::new)),
    TERMINAL_DESCENT_SHIELD_DAMAGE_TAKEN_PERCENT(listener(TerminalDescentListener.SHIELD_DAMAGE_TAKEN_PERCENT_KEY, TerminalDescentListener.class,
            TerminalDescentListener::new)),
    LOW_HULL_TOP_SPEED_PERCENT(new ConditionalStatEffect(PERCENT, liveStat(MutableShipStatsAPI::getMaxSpeed), "stat.topSpeed",
            CombatGate.LOW_HULL::holds)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("hull", CombatGate.LOW_HULL_LEVEL * 100f).styled();
        }
    },
    BALLISTIC_AND_MISSILE_WEAPON_DAMAGE_PERCENT_PER_MISSING_HULL(listener(MissingHullDamageListener.DAMAGE_PERCENT_KEY,
            MissingHullDamageListener.class, MissingHullDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("step", MissingHullDamageListener.MISSING_HULL_PERCENT_PER_STEP)
                    .arg("cap", Math.abs(magnitude) * MissingHullDamageListener.MAX_STEPS).styled();
        }
    },
    ARMOR_DAMAGE_TAKEN_AT_LOW_SPEED_PERCENT(ConditionalStatEffect.damageTaken(PERCENT, liveStat(MutableShipStatsAPI::getArmorDamageTakenMult),
            "stat.armorDamageTaken", HoldingStation::isHoldingStation)) {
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
            return EffectText.msg(this).arg("value", Math.abs(magnitude)).arg("speed", HoldingStation.TOP_SPEED_FRACTION * 100f).styled();
        }
    },
    DAMAGE_TAKEN_NEAR_HELD_OBJECTIVE_MULT(ConditionalTemplatedStat.lessDamageTakenWhile(HeldObjective::isNearby, "range",
            DefenseSkillEffect::describedHeldObjectiveRange)),
    DAMAGE_TAKEN_NEAR_FLAGSHIP_PERCENT(ConditionalTemplatedStat.damageTakenWhile(FlagshipGuard::isGuarding, "range", FlagshipGuard.RANGE)),
    DAMAGE_TAKEN_NEAR_HELD_OBJECTIVE_RANGE_FLAT(statEffect(FLAT, dynamicMod(HeldObjective.RANGE_BONUS_KEY), "stat.heldObjectiveDamageTakenRange", false)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(DAMAGE_TAKEN_NEAR_HELD_OBJECTIVE_MULT);
        }
    },
    DAMAGE_TAKEN_WHILE_RETREATING_PERCENT(ConditionalTemplatedStat.damageTakenWhile(ShipAPI::isRetreating)),
    RAM_PROW_COLLISION_DAMAGE_MULT(listener(CollisionDamageListener.COLLISION_DAMAGE_PERCENT_KEY, CollisionDamageListener.class,
            CollisionDamageListener::new)),
    HULL_DAMAGE_TAKEN_PERCENT_PER_CREW_LOST(listener(CrewLossHullDamageListener.PERCENT_PER_STEP_KEY, CrewLossHullDamageListener.class,
            CrewLossHullDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude).arg("step", CrewLossHullDamageListener.CREW_PER_STEP)
                    .arg("max", CrewLossHullDamageListener.maxReductionPercent(context.magnitudeOf(HULL_DAMAGE_TAKEN_PER_CREW_LOST_MAX_FLAT))).styled();
        }
    },
    HULL_DAMAGE_TAKEN_PER_CREW_LOST_MAX_FLAT(listener(CrewLossHullDamageListener.MAX_REDUCTION_FLAT_KEY,
            CrewLossHullDamageListener.class, CrewLossHullDamageListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(HULL_DAMAGE_TAKEN_PERCENT_PER_CREW_LOST);
        }
    },
    HUNGERING_RIFT_HEALING_PERCENT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            stats.getDynamic().getMod(AssayingRiftEffect.HUNGERING_RIFT_HEAL_MOD_HUMAN_SHIPS).modifyFlat(modId, magnitude / 100f);
        }
    },
    DISPLACER_FAILSAFE_HULL_PERCENT(listener(DisplacerFailsafeListener.HULL_PERCENT_KEY, DisplacerFailsafeListener.class,
            DisplacerFailsafeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("distance", Math.round(DisplacerFailsafeListener.DISPLACE_DISTANCE)).styled();
        }
    };

    public static final float TERMINAL_DESCENT_ENTER_HULL_PERCENT = TerminalDescentListener.ENTER_BELOW_HULL_FRACTION * 100f;
    public static final float TERMINAL_DESCENT_LEAVE_HULL_PERCENT = TerminalDescentListener.LEAVE_ABOVE_HULL_FRACTION * 100f;
    public static final int DISPLACER_FAILSAFE_DISTANCE = Math.round(DisplacerFailsafeListener.DISPLACE_DISTANCE);

    private final EffectBacking backing;

    DefenseSkillEffect() {
        this(null);
    }

    DefenseSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    private static float describedHeldObjectiveRange(DescribeContext context) {
        return HeldObjective.range(context.magnitudeOf(DAMAGE_TAKEN_NEAR_HELD_OBJECTIVE_RANGE_FLAT));
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }

    private static StyledText unhitArmorRegenLine(float magnitude, float deploymentCapPercent) {
        return EffectText.msg(UNHIT_ARMOR_REGEN_PERCENT).arg("seconds", UnhitArmorRegenListener.UNHIT_SECONDS).arg("value", magnitude)
                .arg("range", UnhitArmorRegenListener.ENEMY_SHIP_RANGE).arg("flux", UnhitArmorRegenListener.HARD_FLUX_PER_ARMOR)
                .arg("cap", deploymentCapPercent).styled();
    }

    private static StyledText autoFlareDescription(DefenseSkillEffect effect, float magnitude) {
        return EffectText.msg(effect).arg("value", AutoFlareListener.flaresPerBurst(magnitude)).arg("range", AutoFlareListener.DETECTION_RANGE)
                .arg("seconds", AutoFlareListener.COOLDOWN_SECONDS).styled();
    }

    private static final class StatNames {
        static final String HULL_POINTS = "stat.hullPoints";

        private StatNames() {
        }
    }
}
