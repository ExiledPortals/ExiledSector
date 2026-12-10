package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.compat.LostSectorCompat;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ConditionalStatEffect;
import exiledsector.skills.skilleffect.DerivedStatEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.GatedStatEffect;
import exiledsector.skills.skilleffect.MaxCrewSteps;
import exiledsector.skills.skilleffect.PerCountPercentEffect;
import exiledsector.skills.skilleffect.PerDModMultEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.FragmentSwarms;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.flag;
import static exiledsector.skills.skilleffect.Backings.flagListener;
import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.reductionListener;
import static exiledsector.skills.skilleffect.Backings.multiplierListener;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicMod;
import static exiledsector.skills.skilleffect.StatTarget.liveBonus;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;
import static exiledsector.skills.skilleffect.StatTarget.stat;
import static exiledsector.skills.skilleffect.weapon.CriticalHitStatEffect.critical;
import static exiledsector.skills.skilleffect.weapon.TargetDamageBonusEffect.damageType;
import static exiledsector.skills.skilleffect.weapon.TargetDamageBonusEffect.targetDamage;

public enum WeaponSkillEffect implements BackedSkillEffect {

    WEAPON_DAMAGE_MULT_PER_DMOD(new PerDModMultEffect(WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), "stat.weaponDamagePerDMod", false)),
    WEAPON_RATE_OF_FIRE_PERCENT_PER_DMOD(PerCountPercentEffect.perDMod(WeaponStatFamily.RATE_OF_FIRE.target(WeaponScope.ALL),
            "stat.weaponRateOfFirePerDMod", false)),
    WEAPON_FLUX_COST_PERCENT_PER_DMOD(PerCountPercentEffect.perDMod(WeaponStatFamily.FLUX_COST.target(WeaponScope.ALL),
            "stat.weaponFluxCostPerDMod", true)),
    BALLISTIC_WEAPON_DAMAGE_PER_BURN_LEVEL_MULT(new DerivedStatEffect(WeaponSkillEffect::applyBurnDamage, StatMode.MULT, true)),
    WEAPON_DAMAGE_PER_MAX_CREW_PERCENT(new DerivedStatEffect(WeaponSkillEffect::applyCrewDamage, StatMode.PERCENT, true)) {
        @Override
        public StyledText description(float magnitude) {
            return MaxCrewSteps.describe(this, magnitude);
        }
    },
    ENERGY_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT(new DerivedStatEffect(WeaponSkillEffect::applyEnergySensorRange, null, true)),
    BALLISTIC_WEAPON_RANGE_PER_SENSOR_STRENGTH_FLAT(new DerivedStatEffect(WeaponSkillEffect::applyBallisticSensorRange, null, true)),
    BALLISTIC_AND_ENERGY_WEAPON_AMMO_SAVE_CHANCE_PERCENT(listener(AmmoSaveListener.CHANCE_PERCENT_KEY, AmmoSaveListener.class,
            AmmoSaveListener::new)),
    MISSILE_RELOAD_PERCENT_PER_MINUTE {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public boolean advancesInCombat() {
            return true;
        }

        @Override
        public void advanceInCombat(ShipAPI ship, String modId, float magnitude, float amount) {
            MissileReloader.advance(ship, modId, magnitude, amount);
        }
    },
    PD_WEAPON_RANGE_FLAT(statEffect(FLAT, StatTarget.all(liveBonus(MutableShipStatsAPI::getBeamPDWeaponRangeBonus),
            liveBonus(MutableShipStatsAPI::getNonBeamPDWeaponRangeBonus)), "stat.pointDefenseWeaponRange", false)),
    BALLISTIC_WEAPON_LARGE_OP_COST_FLAT(statEffect(FLAT, dynamicMod(Stats.LARGE_BALLISTIC_MOD), "stat.largeBallisticOpCost", true)),
    BALLISTIC_WEAPON_MEDIUM_OP_COST_FLAT(statEffect(FLAT, dynamicMod(Stats.MEDIUM_BALLISTIC_MOD), "stat.mediumBallisticOpCost", true)),
    SMALL_WEAPON_OP_COST_FLAT(statEffect(FLAT, StatTarget.all(dynamicMod(Stats.SMALL_BALLISTIC_MOD), dynamicMod(Stats.SMALL_ENERGY_MOD),
            dynamicMod(Stats.SMALL_MISSILE_MOD)), "stat.ordnancePointCostOfSmallWeapons", true)),
    NON_MISSILE_WEAPON_RANGE_CAP_FLAT(new DerivedStatEffect(WeaponSkillEffect::capRange, null, true)),
    DAMAGE_TO_FIGHTERS_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToFighters), "stat.damageToFighters", false)),
    DAMAGE_TO_MISSILES_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToMissiles), "stat.damageToMissiles", false)),
    DAMAGE_TO_FRIGATE_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToFrigates), "stat.damageToFrigates", false)),
    DAMAGE_TO_DESTROYER_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToDestroyers), "stat.damageToDestroyers", false)),
    DAMAGE_TO_CRUISER_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToCruisers), "stat.damageToCruisers", false)),
    DAMAGE_TO_CAPITAL_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToCapital), "stat.damageToCapitalShips", false)),
    DAMAGE_TO_DESTROYER_WITHOUT_CAPTAIN_PERCENT(GatedStatEffect.withoutCaptain(PERCENT, stat(MutableShipStatsAPI::getDamageToDestroyers), false)),
    DAMAGE_TO_CRUISER_WITHOUT_CAPTAIN_PERCENT(GatedStatEffect.withoutCaptain(PERCENT, stat(MutableShipStatsAPI::getDamageToCruisers), false)),
    DAMAGE_TO_CAPITAL_WITHOUT_CAPTAIN_PERCENT(GatedStatEffect.withoutCaptain(PERCENT, stat(MutableShipStatsAPI::getDamageToCapital), false)),
    DAMAGE_TO_AUTOMATED_SHIP_PERCENT(targetDamage(AutomatedShipDamageListener.DAMAGE_PERCENT_KEY, AutomatedShipDamageListener.class,
            AutomatedShipDamageListener::new, "stat.damageToAutomatedShips")),
    DAMAGE_TO_CREWED_SHIP_PERCENT(targetDamage(CrewedShipDamageListener.DAMAGE_PERCENT_KEY, CrewedShipDamageListener.class,
            CrewedShipDamageListener::new, "stat.damageToCrewedShips")),
    DAMAGE_TO_HELPLESS_SHIP_PERCENT(targetDamage(HelplessShipDamageListener.DAMAGE_PERCENT_KEY, HelplessShipDamageListener.class,
            HelplessShipDamageListener::new, "stat.damageToHelplessShips")),
    HELPLESS_KILL_PIRATE_FRENZY_STACKS_FLAT(listener(HelplessKillFrenzyListener.STACKS_KEY, HelplessKillFrenzyListener.class,
            HelplessKillFrenzyListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).count(Math.round(magnitude)).arg("seconds", PirateFrenzy.stackSeconds(context))
                    .arg("stacks", PirateFrenzy.MAX_STACKS).styled().append("\n").append(PirateFrenzy.describeStackBonuses());
        }
    },
    PIRATE_FRENZY_SECONDS_FLAT(statEffect(FLAT, dynamicMod(PirateFrenzy.EXTRA_SECONDS_KEY), "stat.pirateFrenzySeconds", false)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }

        @Override
        public Set<SkillEffect> refines() {
            return Set.of(AuraSkillEffect.PIRATE_FRENZY_ON_NEARBY_DESTRUCTION_RANGE_FLAT, HELPLESS_KILL_PIRATE_FRENZY_STACKS_FLAT);
        }
    },
    PIRATE_FRENZY_FLUX_DISSIPATION_PERCENT_PER_STACK(listener(PirateFrenzy.FLUX_DISSIPATION_PERCENT_PER_STACK_KEY, PirateFrenzy.class,
            PirateFrenzy::new)),
    OPENING_WEAPON_DAMAGE_PERCENT(new ConditionalStatEffect(PERCENT, WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), "weapon.stat.DAMAGE",
            OpeningVolley::isUnderway)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("seconds", OpeningVolley.SECONDS).styled();
        }
    },
    WEAPON_DAMAGE_WHILE_SWARM_FULL_PERCENT(new ConditionalStatEffect(PERCENT, WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), null,
            ship -> FragmentSwarms.isFull(FragmentSwarms.swarmOf(ship)))) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    WEAPON_DAMAGE_WHILE_SWARM_LOW_PERCENT(new ConditionalStatEffect(PERCENT, WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), null,
            ship -> FragmentSwarms.isBelow(FragmentSwarms.swarmOf(ship), FragmentSwarms.LOW_PERCENT / 100f))) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("full", FragmentSwarms.LOW_PERCENT).styled();
        }
    },
    NON_POINT_DEFENSE_WEAPON_DAMAGE_PERCENT(listener(NonPointDefenseDamageListener.DAMAGE_PERCENT_KEY, NonPointDefenseDamageListener.class,
            NonPointDefenseDamageListener::new)),
    CRITICAL_STRIKE_CHANCE_PERCENT(statEffect(PERCENT, new StatTarget.CriticalHit(WeaponScope.ALL, CriticalHits.Stat.CHANCE),
            "stat.criticalStrikeChance", false)),
    CRITICAL_STRIKE_MULTIPLIER_PERCENT(statEffect(PERCENT, new StatTarget.CriticalHit(WeaponScope.ALL, CriticalHits.Stat.DAMAGE_BONUS),
            "stat.criticalStrikeMultiplier", false)),
    CRITICAL_STRIKE_CHANCE_LUCKY(flag(CriticalHits.LUCKY_CHANCE_KEY)),
    CRITICAL_STRIKE_UNSTABLE_FRAGMENT(flag(CriticalHits.UNSTABLE_FRAGMENT_KEY)),
    CRITICAL_STRIKE_CHANCE_FLAT(critical(FLAT, WeaponScope.ALL, CriticalHits.Stat.CHANCE)),
    BALLISTIC_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT(critical(FLAT, WeaponScope.BALLISTIC, CriticalHits.Stat.CHANCE)),
    NON_BEAM_ENERGY_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT(critical(FLAT, WeaponScope.NON_BEAM_ENERGY, CriticalHits.Stat.CHANCE)),
    BEAM_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT(critical(FLAT, WeaponScope.BEAM, CriticalHits.Stat.CHANCE)),
    MISSILE_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT(critical(FLAT, WeaponScope.MISSILE, CriticalHits.Stat.CHANCE)),
    CRITICAL_STRIKE_MULTIPLIER_FLAT(critical(FLAT, WeaponScope.ALL, CriticalHits.Stat.DAMAGE_BONUS)),
    NON_BEAM_ENERGY_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT(critical(FLAT, WeaponScope.NON_BEAM_ENERGY, CriticalHits.Stat.DAMAGE_BONUS)),
    BEAM_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT(critical(FLAT, WeaponScope.BEAM, CriticalHits.Stat.DAMAGE_BONUS)),
    CRITICAL_STRIKE_CHANCE_AGAINST_HELPLESS_SHIP_FLAT(critical(FLAT, WeaponScope.ALL, CriticalHits.Stat.CHANCE_AGAINST_HELPLESS)),
    CRITICAL_STRIKE_HARD_FLUX_VENT_PERCENT(listener(CriticalHitListener.HARD_FLUX_VENT_PERCENT_KEY, CriticalHitListener.class,
            CriticalHitListener::new)),
    CRITICAL_STRIKE_AMMO_RELOAD_FLAT(listener(CriticalHitListener.AMMO_RELOAD_KEY, CriticalHitListener.class, CriticalHitListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).count(Math.round(magnitude)).styled();
        }
    },
    CRITICAL_STRIKE_NO_EXTRA_DAMAGE(flagListener(CriticalHits.NO_EXTRA_DAMAGE_KEY, CriticalHitListener.class, CriticalHitListener::new)),
    CRITICAL_STRIKE_ALLY_RATE_OF_FIRE_PERCENT(listener(KillChainBroadcast.RATE_OF_FIRE_PERCENT_KEY, CriticalHitListener.class,
            CriticalHitListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", KillChainBroadcast.RANGE)
                    .arg("seconds", KillChainBroadcast.BUFF_SECONDS).styled();
        }
    },
    EMP_DAMAGE_PERCENT(listener(EmpDamageListener.EMP_INCREASED_PERCENT_KEY, EmpDamageListener.class, EmpDamageListener::new)),
    EMP_DAMAGE_MULT(multiplierListener(EmpDamageListener.EMP_MORE_PERCENT_KEY, EmpDamageListener.class, EmpDamageListener::new)),
    KINETIC_DAMAGE_PERCENT(damageType(DamageTypeListener.KINETIC_PERCENT_KEY, "stat.kineticDamage")),
    HIGH_EXPLOSIVE_DAMAGE_PERCENT(damageType(DamageTypeListener.HIGH_EXPLOSIVE_PERCENT_KEY, "stat.highExplosiveDamage")),
    ENERGY_DAMAGE_PERCENT(damageType(DamageTypeListener.ENERGY_PERCENT_KEY, "stat.energyDamage")),
    FRAGMENTATION_DAMAGE_PERCENT(damageType(DamageTypeListener.FRAGMENTATION_PERCENT_KEY, "stat.fragmentationDamage")),
    FRAGMENTATION_DAMAGE_MULT(multiplierListener(DamageTypeListener.FRAGMENTATION_MORE_PERCENT_KEY, DamageTypeListener.class, DamageTypeListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.MULT.describeStat(magnitude, "stat.fragmentationDamage");
        }
    },
    DAMAGE_TO_DISTANT_TARGETS_PERCENT(listener(DistantTargetDamageListener.DAMAGE_PERCENT_KEY, DistantTargetDamageListener.class,
            DistantTargetDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("range", Math.round(DistantTargetDamageListener.MIN_DISTANCE)).styled();
        }
    },
    DAMAGE_TO_SLOWER_SHIP_PERCENT(targetDamage(SlowerShipDamageListener.DAMAGE_PERCENT_KEY, SlowerShipDamageListener.class,
            SlowerShipDamageListener::new, "stat.damageToSlowerShips")),
    DAMAGE_TO_ISOLATED_SHIP_PERCENT(listener(IsolatedShipDamageListener.DAMAGE_PERCENT_KEY, IsolatedShipDamageListener.class,
            IsolatedShipDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("range", IsolatedShipDamageListener.ALLY_RANGE).styled();
        }
    },
    DAMAGE_TO_PRISTINE_SHIP_PERCENT(targetDamage(PristineShipDamageListener.DAMAGE_PERCENT_KEY, PristineShipDamageListener.class,
            PristineShipDamageListener::new, "stat.damageToPristineShips")),
    HIT_STRENGTH_PERCENT(statEffect(PERCENT, liveBonus(MutableShipStatsAPI::getHitStrengthBonus), "stat.hitStrength", false)),
    DAMAGE_TO_SHIELDS_MULT(statEffect(MULT, liveStat(MutableShipStatsAPI::getDamageToTargetShieldsMult), "stat.damageToShields", false)),
    PROJECTILE_SPEED_PERCENT(statEffect(PERCENT, liveStat(MutableShipStatsAPI::getProjectileSpeedMult), "stat.projectileSpeed", false)),
    HARDLIGHT_FOCUS_BEAM_DAMAGE_MULT(multiplierListener(HardlightFocus.DAMAGE_PERCENT_PER_RANGE_KEY, HardlightFocusListener.class,
            HardlightFocusListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude)
                    .arg("medium", oneDecimal(magnitude * HardlightFocus.MEDIUM_DAMAGE_SHARE))
                    .arg("large", oneDecimal(magnitude * HardlightFocus.LARGE_DAMAGE_SHARE))
                    .arg("smallCap", Math.round(HardlightFocus.SMALL_RANGE_CAP))
                    .arg("mediumCap", Math.round(HardlightFocus.MEDIUM_RANGE_CAP))
                    .arg("largeCap", Math.round(HardlightFocus.LARGE_RANGE_CAP))
                    .arg("step", Math.round(HardlightFocus.RANGE_STEP)).styled();
        }
    },
    MISSILE_PREFABRICATED_AMMO_SECONDS_FLAT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            MissilePrefabrication.stock(ship, modId, magnitude);
        }
    },
    MISSILE_PREFABRICATED_AMMO_REGEN_KEPT_PERCENT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            MissilePrefabrication.keepRegen(ship, magnitude);
        }
    },
    MISSILE_WEAPON_AMMO_PERCENT_PER_FIGHTER_BAY {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            stats.getMissileAmmoBonus().modifyPercent(modId, bays * magnitude);
        }

        @Override
        public StyledText description(float magnitude) {
            return PERCENT.describeStat(magnitude, "stat.missileWeaponAmmoCapacityPerFighterBay");
        }
    },
    NON_BEAM_WEAPON_TURN_RATE_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getWeaponTurnRateBonus), "stat.nonBeamWeaponTurnRate", false)),
    WEAPON_MALFUNCTION_PERCENT(statEffect(PERCENT, new StatTarget.PercentagePoints(MutableShipStatsAPI::getWeaponMalfunctionChance),
            "stat.weaponMalfunctionChance", true)),
    PD_IGNORES_DECOY_FLARES(flag(Stats.PD_IGNORES_FLARES)),
    PD_BEST_TARGET_LEADING(flag(Stats.PD_BEST_TARGET_LEADING)),
    BEAM_WEAPON_INSTANT_TRAVEL(flag(InstantBeams.KEY)) {
        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            InstantBeams.apply(ship);
        }
    },
    BEAM_WEAPON_DOUBLE_HELIX(flag(HelixBeams.KEY)) {
        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            HelixBeams.apply(ship);
        }
    },
    PD_DAMAGE_TO_MISSILES_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getDamageToMissiles),
            "stat.pointDefenseDamageToMissiles", false)),
    PD_RECLASSIFY_SMALL_WEAPONS {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        }

        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            for (WeaponAPI weapon : ship.getAllWeapons()) {
                boolean sizeMatches = weapon.getSize() == WeaponSize.SMALL;
                if (sizeMatches && weapon.getType() != WeaponType.MISSILE && !weapon.hasAIHint(AIHints.STRIKE)) {
                    weapon.setPD(true);
                }
            }
        }
    },
    BALLISTIC_COUNTS_AS_ENERGY(flag(BallisticAsEnergy.KEY)),
    BALLISTIC_SLOTS_HYBRID(new SlotConversionBacking(WeaponType.BALLISTIC, null, WeaponType.HYBRID)),
    ENERGY_SLOTS_BALLISTIC(new SlotConversionBacking(WeaponType.ENERGY, null, WeaponType.BALLISTIC)),
    BALLISTIC_SLOTS_ENERGY(new SlotConversionBacking(WeaponType.BALLISTIC, null, WeaponType.ENERGY)),
    MISSILE_SLOTS_ENERGY(new SlotConversionBacking(WeaponType.MISSILE, null, WeaponType.ENERGY)),
    SMALL_SLOTS_UNIVERSAL(new SlotConversionBacking(null, WeaponSize.SMALL, WeaponType.UNIVERSAL)),
    ARCHAIC_WEAPON_RANGE_PERCENT(listener(ArchaicWeaponRangeListener.RANGE_PERCENT_KEY, ArchaicWeaponRangeListener.class,
            ship -> new ArchaicWeaponRangeListener())),
    MEDIUM_ENERGY_SLOT_WEAPON_RANGE_FLAT(listener(EnergySlotRangeListener.MEDIUM_SLOT_RANGE_FLAT_KEY,
            EnergySlotRangeListener.class, ship -> new EnergySlotRangeListener())),
    ENERGY_SLOT_WEAPON_RANGE_FLAT(listener(EnergySlotRangeListener.ANY_SLOT_RANGE_FLAT_KEY,
            EnergySlotRangeListener.class, ship -> new EnergySlotRangeListener())),
    BALLISTIC_RANGEFINDER_BONUS_PERCENT(listener(BallisticRangefinderListener.BONUS_PERCENT_KEY,
            BallisticRangefinderListener.class, BallisticRangefinderListener::new)),
    MISSILE_AUTOLOADER_CAPACITY_PERCENT(listener(MissileAutoloaderListener.CAPACITY_PERCENT_KEY,
            MissileAutoloaderListener.class, MissileAutoloaderListener::new)),
    MISSILE_RESERVE_RELOAD_PERCENT(listener(ReserveRacksListener.RELOAD_PERCENT_KEY, ReserveRacksListener.class, ReserveRacksListener::new)),
    MISSILE_AUTOLOADER_COOLDOWN_FLAT(listener(MissileAutoloaderListener.COOLDOWN_SECONDS_KEY,
            MissileAutoloaderListener.class, MissileAutoloaderListener::new)) {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }
    },
    NON_BEAM_WEAPON_DAMAGE_PER_SPEED_PERCENT(listener(InertialSuperchargerListener.DAMAGE_PERCENT_PER_SPEED_KEY,
            InertialSuperchargerListener.class, InertialSuperchargerListener::new)),
    AUGMENTED_INERTIAL_PROJECTILE_SPEED_PERCENT(listener(InertialSuperchargerListener.AUGMENTED_PROJECTILE_SPEED_KEY,
            InertialSuperchargerListener.class, InertialSuperchargerListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return LostSectorCompat.isModEnabled() ? super.description(magnitude) : null;
        }
    },
    FUROR_RATE_OF_FIRE_PERCENT(listener(FurorListener.RATE_OF_FIRE_PERCENT_KEY, FurorListener.class, FurorListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return FurorListener.DAMAGE_FOR_FULL_FUROR.withShipSizeArgs(EffectText.msg(this).arg("value", magnitude))
                    .arg("decay", FurorListener.DECAY_PERCENT_PER_SECOND).styled();
        }
    },
    THERMO_ACCELERATOR_TURRET_FLUX_COST_MULT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float reduction = TurretFluxCost.reductionPercent(stats.getVariant(), magnitude);
            if (reduction > 0f) {
                WeaponStatFamily.FLUX_COST.target(WeaponScope.ALL).apply(stats, modId, MULT, -reduction);
            }
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", TurretFluxCost.REDUCTION_PERCENT_PER_HARDPOINT).arg("max", magnitude).styled();
        }
    },
    HARDPOINT_WEAPONS_DISABLED(listener(HardpointLockoutListener.class, HardpointLockoutListener::new)),
    SOLARIS_OVERDRIVE_SECONDS_FLAT(listener(SolarisOverdriveListener.SECONDS_KEY, SolarisOverdriveListener.class, SolarisOverdriveListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            List<StyledText> lines = new ArrayList<>();
            lines.add(EffectText.msg(this).arg("value", magnitude).styled());
            lines.add(EffectText.msg(this, "noFlux").styled());
            for (SkillEffect bonus : List.of(SOLARIS_OVERDRIVE_PROJECTILE_SPEED_PERCENT, SOLARIS_OVERDRIVE_RATE_OF_FIRE_PERCENT)) {
                float bonusMagnitude = context.magnitudeOf(bonus);
                if (bonusMagnitude != 0f) {
                    lines.add(EffectText.msg(bonus, "bullet").arg("value", bonusMagnitude).styled());
                }
            }
            lines.add(StyledText.EMPTY);
            lines.add(EffectText.msg(this, "cooldown").arg("cooldown", SolarisOverdriveListener.COOLDOWN_SECONDS).styled());
            return StyledText.join(StyledText.of("\n"), lines);
        }
    },
    SOLARIS_OVERDRIVE_PROJECTILE_SPEED_PERCENT(listener(SolarisOverdriveListener.PROJECTILE_SPEED_PERCENT_KEY, SolarisOverdriveListener.class,
            SolarisOverdriveListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(SOLARIS_OVERDRIVE_SECONDS_FLAT);
        }
    },
    SOLARIS_OVERDRIVE_RATE_OF_FIRE_PERCENT(listener(SolarisOverdriveListener.RATE_OF_FIRE_PERCENT_KEY, SolarisOverdriveListener.class,
            SolarisOverdriveListener::new)) {
        @Override
        public Set<SkillEffect> refines() {
            return Set.of(SOLARIS_OVERDRIVE_SECONDS_FLAT);
        }
    },
    PLASMA_AGGREGATOR_FIRE_RATE_MULT(multiplierListener(PlasmaAggregatorListener.FIRE_RATE_PERCENT_KEY, PlasmaAggregatorListener.class,
            PlasmaAggregatorListener::new)),
    PLASMA_AGGREGATOR_FLUX_COST_MULT(reductionListener(PlasmaAggregatorListener.FLUX_COST_PERCENT_KEY, PlasmaAggregatorListener.class,
            PlasmaAggregatorListener::new)),
    SUPERCONDUCTING_CONDUITS_FIRE_RATE_MULT(multiplierListener(SuperconductingConduitsListener.FIRE_RATE_PERCENT_KEY,
            SuperconductingConduitsListener.class, SuperconductingConduitsListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return SuperconductingConduitsListener.FULL_BONUS_ORDNANCE_POINTS.withShipSizeArgs(EffectText.msg(this).arg("value", magnitude))
                    .arg("divisor", SuperconductingConduitsListener.WEAKEST_BONUS_DIVISOR).styled();
        }
    },
    SHROUDED_LENS_DAMAGE_PERCENT(listener(ShroudedDamageListener.LENS_DAMAGE_PERCENT_KEY, ShroudedDamageListener.class,
            ShroudedDamageListener::new)),
    RIFT_LIGHTNING_DAMAGE_PERCENT(listener(ShroudedDamageListener.RIFT_LIGHTNING_DAMAGE_PERCENT_KEY, ShroudedDamageListener.class,
            ShroudedDamageListener::new)),
    RIFT_EXPLOSION_DAMAGE_PERCENT(listener(RiftExplosionDamageListener.DAMAGE_PERCENT_KEY, RiftExplosionDamageListener.class,
            RiftExplosionDamageListener::forShip));


    private final EffectBacking backing;

    WeaponSkillEffect() {
        this(null);
    }

    WeaponSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    static void capRange(MutableShipStatsAPI stats, String modId, float cap) {
        MutableStat threshold = stats.getWeaponRangeThreshold();
        threshold.unmodifyFlat(modId);
        float otherThreshold = threshold.getModifiedValue();
        float cappedThreshold = otherThreshold > 0f ? Math.min(otherThreshold, cap) : cap;
        threshold.modifyFlat(modId, cappedThreshold - otherThreshold);
        stats.getWeaponRangeMultPastThreshold().modifyMult(modId, 0f);
    }

    private static void applyBurnDamage(MutableShipStatsAPI stats, String modId, float magnitude) {
        MutableStat burnLevel = stats.getMaxBurnLevel();
        float burnOverDefault = Math.max(0f, burnLevel.getModifiedValue() - burnLevel.getBaseValue());
        WeaponStatFamily.DAMAGE.target(WeaponScope.BALLISTIC).apply(stats, modId, StatMode.MULT, burnOverDefault * magnitude);
    }

    private static void applyCrewDamage(MutableShipStatsAPI stats, String modId, float magnitude) {
        WeaponStatFamily.DAMAGE.target(WeaponScope.ALL).apply(stats, modId, StatMode.PERCENT, MaxCrewSteps.of(stats) * magnitude);
    }

    private static void applyEnergySensorRange(MutableShipStatsAPI stats, String modId, float magnitude) {
        applySensorRange(stats, modId, magnitude, WeaponScope.ENERGY);
        if (BallisticAsEnergy.active(stats)) {
            applySensorRange(stats, modId, magnitude, WeaponScope.BALLISTIC);
        } else {
            WeaponStatFamily.RANGE.target(WeaponScope.BALLISTIC).remove(stats, modId);
        }
    }

    private static void applyBallisticSensorRange(MutableShipStatsAPI stats, String modId, float magnitude) {
        applySensorRange(stats, modId, magnitude, WeaponScope.BALLISTIC);
    }

    private static float oneDecimal(float value) {
        return Math.round(value * 10f) / 10f;
    }

    private static void applySensorRange(MutableShipStatsAPI stats, String modId, float magnitude, WeaponScope scope) {
        WeaponStatFamily.RANGE.target(scope).apply(stats, modId, StatMode.FLAT, stats.getSensorStrength().getModifiedValue() * magnitude);
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }
}
