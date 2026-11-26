package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.DerivedStatEffect;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.GatedStatEffect;
import exiledsector.skills.skilleffect.PerDModMultEffect;
import exiledsector.skills.skilleffect.PerDModPercentEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.special.PerShroudedPercentEffect;

import static exiledsector.skills.skilleffect.Backings.flag;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.all;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicMod;
import static exiledsector.skills.skilleffect.StatTarget.dynamicStat;
import static exiledsector.skills.skilleffect.StatTarget.scaled;
import static exiledsector.skills.skilleffect.StatTarget.stat;
import static exiledsector.skills.skilleffect.logistics.FleetContributionEffect.anyFleetContribution;
import static exiledsector.skills.skilleffect.logistics.FleetContributionEffect.playerFleetContribution;

public enum LogisticsSkillEffect implements BackedSkillEffect {

    FUEL_CAPACITY_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getFuelMod), "stat.fuelCapacity", false)),
    FUEL_CAPACITY_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getFuelMod), "stat.fuelCapacity", false)),
    FUEL_CAPACITY_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getFuelMod), "stat.fuelCapacity", false)),
    CARGO_CAPACITY_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getCargoMod), "stat.cargoCapacity", false)),
    CARGO_CAPACITY_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getCargoMod), "stat.cargoCapacity", false)),
    CARGO_CAPACITY_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getCargoMod), "stat.cargoCapacity", false)),
    CARGO_CAPACITY_PER_FIGHTER_BAY {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            stats.getCargoMod().modifyFlat(modId, bays * magnitude);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.FLAT.describeStat(magnitude, "stat.cargoCapacityPerFighterBay");
        }
    },
    FUEL_CAPACITY_PER_FIGHTER_BAY {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            stats.getFuelMod().modifyFlat(modId, bays * magnitude);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.FLAT.describeStat(magnitude, "stat.fuelCapacityPerFighterBay");
        }
    },
    CREW_CAPACITY_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getMaxCrewMod), "stat.crewCapacity", false)),
    CREW_CAPACITY_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getMaxCrewMod), "stat.crewCapacity", false)),
    CREW_CAPACITY_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getMaxCrewMod), "stat.crewCapacity", false)),
    BURN_LEVEL_FLAT(statEffect(FLAT, stat(MutableShipStatsAPI::getMaxBurnLevel), "stat.maxBurnLevel", false)),
    TOW_SLOWEST_SHIP_BURN_LEVEL_FLAT(anyFleetContribution(TowLines.TOW_BURN_LEVEL_KEY)),
    SENSOR_PROFILE_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getSensorProfile), "stat.sensorProfile", true)),
    SENSOR_PROFILE_MULT(statEffect(MULT, stat(MutableShipStatsAPI::getSensorProfile), "stat.sensorProfile", true)),
    SENSOR_PROFILE_WITHOUT_PHASE_CLOAK_MULT(GatedStatEffect.withoutPhaseCloak(MULT, stat(MutableShipStatsAPI::getSensorProfile), true)),
    PHASE_HULL_SENSOR_PROFILE_PERCENT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            ShipVariantAPI variant = stats.getVariant();
            if (variant != null && variant.getHullSpec() != null && variant.getHullSpec().isPhase()) {
                stats.getSensorProfile().modifyPercent(modId, magnitude);
            }
        }

        @Override
        public StyledText description(float magnitude) {
            return PERCENT.describeStat(magnitude, "stat.sensorProfileOnPhaseHulls");
        }

        @Override
        public boolean lowerIsBetter() {
            return true;
        }
    },
    SENSOR_STRENGTH_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getSensorStrength), "stat.sensorStrength", false)),
    SENSOR_STRENGTH_FLAT(statEffect(FLAT, stat(MutableShipStatsAPI::getSensorStrength), "stat.sensorStrength", false)),
    SENSOR_STRENGTH_ALWAYS_COUNTS(flag(FleetWideEffects.SENSOR_STRENGTH_ALWAYS_COUNTS_KEY)),
    SENSOR_STRENGTH_PERCENT_PER_FRAGMENT_SWARM(statEffect(FLAT, dynamicMod(FleetWideEffects.SWARM_SENSOR_STRENGTH_KEY),
            "stat.fleetSensorStrengthPerFragmentSwarm", false)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    SENSOR_PROFILE_PERCENT_PER_SHROUDED_SHIP(statEffect(FLAT, dynamicMod(FleetWideEffects.SHROUDED_SENSOR_PROFILE_KEY),
            "stat.fleetSensorProfilePerShroudedShip", true)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.abs(magnitude))
                    .arg("max", FleetWideEffects.MAX_SHROUDED_SENSOR_PROFILE_REDUCTION).styled();
        }
    },
    TERRAIN_MOVEMENT_PENALTY_PERCENT(statEffect(FLAT, dynamicMod(FleetWideEffects.TERRAIN_MOVEMENT_PENALTY_KEY), "stat.terrainMovementPenalty", true)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).arg("max", FleetWideEffects.MAX_TERRAIN_MOVEMENT_PENALTY_REDUCTION_PERCENT).styled();
        }
    },
    MOVE_SLOW_BURN_LEVEL_FLAT(statEffect(FLAT, dynamicMod(FleetWideEffects.MOVE_SLOW_BURN_LEVEL_KEY), "stat.moveSlowBurnLevel", false)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", FleetWideEffects.MAX_MOVE_SLOW_BURN_LEVEL_BONUS).styled();
        }
    },
    TRANSPONDER_OFF_SENSOR_PROFILE_PERCENT(statEffect(FLAT, dynamicMod(FleetWideEffects.TRANSPONDER_OFF_SENSOR_PROFILE_KEY),
            "stat.fleetSensorProfileTransponderOff", true)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", Math.abs(magnitude))
                    .arg("max", FleetWideEffects.MAX_TRANSPONDER_OFF_SENSOR_PROFILE_REDUCTION).styled();
        }
    },
    TRANSPONDER_OFF_BURN_LEVEL_FLAT(statEffect(FLAT, dynamicMod(FleetWideEffects.TRANSPONDER_OFF_BURN_LEVEL_KEY),
            "stat.maxBurnLevel", false)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    MOVE_SLOW_SUPPLY_USE_MULT(playerFleetContribution(FleetWideEffects.MOVE_SLOW_SUPPLY_USE_KEY).reportedAs(MULT)) {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public StyledText description(float magnitude) {
            return EffectText.signed(this, magnitude).styled();
        }
    },
    COMBAT_VISION(statEffect(FLAT, bonus(MutableShipStatsAPI::getSightRadiusMod), "stat.inCombatSensorVisionRange", false)),
    MIN_CREW_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getMinCrewMod), StatNames.MIN_CREW_REQUIRED, true)),
    MIN_CREW_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getMinCrewMod), StatNames.MIN_CREW_REQUIRED, true)),
    MIN_CREW_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getMinCrewMod), StatNames.MIN_CREW_REQUIRED, true)),
    MIN_CREW_PER_FIGHTER_BAY {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            stats.getMinCrewMod().modifyFlat(modId, bays * magnitude);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.FLAT.describeStat(magnitude, "stat.minimumCrewRequiredPerFighterBay");
        }
    },
    MIN_CREW_PERCENT_PER_FIGHTER_BAY {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            float total = Math.max(bays * magnitude, -80f);
            stats.getMinCrewMod().modifyPercent(modId, total);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, "stat.minimumCrewPerBay");
        }
    },
    SUPPLIES_PER_MONTH_PERCENT_PER_FIGHTER_BAY {
        @Override
        public boolean lowerIsBetter() {
            return true;
        }

        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            float bays = stats.getNumFighterBays().getBaseValue();
            float total = Math.max(bays * magnitude, -80f);
            stats.getSuppliesPerMonth().modifyPercent(modId, total);
        }

        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, "stat.supplyUseForMaintenancePerBay");
        }
    },
    SUPPLIES_PER_MONTH_MULT(statEffect(MULT, stat(MutableShipStatsAPI::getSuppliesPerMonth), "stat.supplyUseForMaintenance", true)),
    SUPPLIES_TO_RECOVER_MULT(statEffect(MULT, stat(MutableShipStatsAPI::getSuppliesToRecover), "stat.suppliesToRecover", true)),
    FUEL_USE_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getFuelUseMod), "stat.fuelConsumptionRate", true)),
    FUEL_AND_SUPPLY_USE_MULT_PER_DMOD(new PerDModMultEffect(all(bonus(MutableShipStatsAPI::getFuelUseMod), stat(MutableShipStatsAPI::getSuppliesPerMonth)),
            "stat.fuelAndSupplyUsePerDMod", true)),
    DEPLOYMENT_POINTS_PERCENT_PER_DMOD(new PerDModPercentEffect(dynamicMod(Stats.DEPLOYMENT_POINTS_MOD), "stat.deploymentPointsPerDMod", true)),
    REMOVE_CIVILIAN_HULL_PENALTY {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            stats.getSensorStrength().unmodify("civgrade");
            stats.getSensorProfile().unmodify("civgrade");
        }
    },
    CREW_LOSS_PERCENT(statEffect(PERCENT, stat(MutableShipStatsAPI::getCrewLossMult), "stat.crewCasualties", true)),
    CREW_LOSS_MULT(statEffect(MULT, stat(MutableShipStatsAPI::getCrewLossMult), "stat.crewCasualties", true)),
    CREW_LOSS_PERCENT_PER_SHROUDED(new PerShroudedPercentEffect(stat(MutableShipStatsAPI::getCrewLossMult), "stat.crewCasualtiesPerShrouded", true)),
    PEAK_TIME_CREW_LOSS_FLAT(statEffect(FLAT, scaled(dynamicMod("so_crew_loss_mod"), 0.01f), "stat.crewCasualties", true)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.templated(this, magnitude);
        }
    },
    CREW_SALARY_MULT(statEffect(MULT, dynamicStat("ship_crew_salary_mult"), "stat.crewSalaries", true)),
    SURVEY_COST_REDUCTION_HEAVY_MACHINERY(statEffect(FLAT, dynamicMod("survey_cost_reduction_heavy_machinery"),
            "stat.surveyHeavyMachinery", true)) {
        @Override
        public StyledText description(float magnitude) {
            return FLAT.describeStat(-magnitude, YOUR_FLEET, "stat.surveyHeavyMachinery");
        }
    },
    SURVEY_COST_REDUCTION_SUPPLIES(statEffect(FLAT, dynamicMod("survey_cost_reduction_supplies"),
            "stat.surveySupplies", true)) {
        @Override
        public StyledText description(float magnitude) {
            return FLAT.describeStat(-magnitude, YOUR_FLEET, "stat.surveySupplies");
        }
    },
    GROUND_SUPPORT_FLAT(statEffect(FLAT, dynamicMod(Stats.FLEET_GROUND_SUPPORT),
            "stat.raidStrength", false)) {
        @Override
        public StyledText description(float magnitude) {
            return FLAT.describeStat(magnitude, YOUR_FLEET, "stat.raidStrength");
        }
    },
    FLEET_BOMBARD_COST_REDUCTION_FLAT(statEffect(FLAT, dynamicMod(Stats.FLEET_BOMBARD_COST_REDUCTION), "stat.bombardmentFuelCost", true)) {
        @Override
        public StyledText description(float magnitude) {
            return FLAT.describeStat(-magnitude, YOUR_FLEET, "stat.bombardmentFuelCost");
        }
    },
    GROUND_SUPPORT_PER_MAX_CREW_PERCENT(new DerivedStatEffect(LogisticsSkillEffect::applyCrewGroundSupport, null, false)),
    GROUND_SUPPORT_PER_CARGO_AND_FUEL_PERCENT(new DerivedStatEffect(LogisticsSkillEffect::applyHoldGroundSupport, null, false)),
    CORONA_RESISTANCE_MULT(statEffect(MULT, dynamicStat(Stats.CORONA_EFFECT_MULT),
            "stat.coronaAndStormCrLoss", true)),
    FLEET_CORONA_RESISTANCE_MULT(anyFleetContribution(FleetWideEffects.CORONA_RESISTANCE_CONTRIBUTION_KEY)),
    POST_BATTLE_SALVAGE_PERCENT(playerFleetContribution(FleetWideEffects.POST_BATTLE_SALVAGE_CONTRIBUTION_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.postBattleSalvageRecoveredFleetWide");
        }
    },
    BLACK_HOLE_HULL_ITEM_PERCENT(playerFleetContribution(BlackHoleSalvage.HULL_ITEM_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.blackHoleHullItemQuantity");
        }
    },
    ITEM_QUANTITY_PERCENT(playerFleetContribution(FoundItemQuantity.ITEM_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.itemQuantity");
        }
    },
    HULL_ITEM_QUANTITY_PERCENT(playerFleetContribution(FoundItemQuantity.HULL_ITEM_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.hullItemQuantity");
        }
    },
    CRAFTING_ITEM_QUANTITY_PERCENT(playerFleetContribution(FoundItemQuantity.CRAFTING_ITEM_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.craftingItemQuantity");
        }
    },
    FEEDSTOCK_QUANTITY_PERCENT(playerFleetContribution(FoundItemQuantity.FEEDSTOCK_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.feedstockQuantity");
        }
    },
    POST_BATTLE_WEAPON_SALVAGE_PERCENT(playerFleetContribution(SalvagedArmaments.CONTRIBUTION_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return StatMode.PERCENT.describeStat(magnitude, YOUR_FLEET, "stat.postBattleWeaponAndWingSalvage");
        }
    },
    POST_BATTLE_SUPPLIES_PERCENT_OF_DEFEATED_DEPLOYMENT_POINTS(playerFleetContribution(ForgeSupplies.CONTRIBUTION_KEY)),
    FUEL_USE_REDUCTION_PERCENT_WHILE_HALF_FUELED(playerFleetContribution(FleetWideEffects.HALF_FUELED_FUEL_USE_KEY)),
    SUPPLY_USE_REDUCTION_PERCENT_PER_HULL_TYPE(playerFleetContribution(FleetWideEffects.SUPPLY_USE_PER_HULL_TYPE_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", FleetWideEffects.MAX_SUPPLY_USE_PER_HULL_TYPE_REDUCTION).styled();
        }
    },
    FUEL_USE_REDUCTION_PERCENT_PER_HULL_TYPE(playerFleetContribution(FleetWideEffects.FUEL_USE_PER_HULL_TYPE_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", FleetWideEffects.MAX_FUEL_USE_PER_HULL_TYPE_REDUCTION).styled();
        }
    },
    RECOVERED_SHIP_DMOD_AVOID_CHANCE_PERCENT(playerFleetContribution(RecoveryDModAvoidance.CHANCE_PERCENT_KEY)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", RecoveryDModAvoidance.MAX_CHANCE_PERCENT).styled();
        }
    },
    PHASE_FIELD_CONTRIBUTION_PERCENT(playerFleetContribution(FleetWideEffects.PHASE_FIELD_CONTRIBUTION_KEY)) {
        @Override
        public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
            FleetWideEffects.markPhaseFieldStale();
        }
    };

    private static final String CREW_GROUND_SUPPORT_SUFFIX = "_crewGroundSupport";
    private static final String HOLD_GROUND_SUPPORT_SUFFIX = "_holdGroundSupport";
    private static final String YOUR_FLEET = "subject.yourFleet";

    private final EffectBacking backing;

    LogisticsSkillEffect() {
        this(null);
    }

    LogisticsSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    private static void applyCrewGroundSupport(MutableShipStatsAPI stats, String modId, float magnitude) {
        ShipVariantAPI variant = stats.getVariant();
        if (variant == null || variant.getHullSpec() == null) return;
        float maxCrew = (int) stats.getMaxCrewMod().computeEffective(variant.getHullSpec().getMaxCrew());
        stats.getDynamic().getMod(Stats.FLEET_GROUND_SUPPORT).modifyFlat(modId + CREW_GROUND_SUPPORT_SUFFIX, maxCrew * magnitude / 100f);
    }

    private static void applyHoldGroundSupport(MutableShipStatsAPI stats, String modId, float magnitude) {
        ShipVariantAPI variant = stats.getVariant();
        if (variant == null || variant.getHullSpec() == null) return;
        float cargo = (int) stats.getCargoMod().computeEffective(variant.getHullSpec().getCargo());
        float fuel = (int) stats.getFuelMod().computeEffective(variant.getHullSpec().getFuel());
        stats.getDynamic().getMod(Stats.FLEET_GROUND_SUPPORT).modifyFlat(modId + HOLD_GROUND_SUPPORT_SUFFIX, (cargo + fuel) * magnitude / 100f);
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }

    private static final class StatNames {
        static final String MIN_CREW_REQUIRED = "stat.minimumCrewRequired";

        private StatNames() {
        }
    }
}
