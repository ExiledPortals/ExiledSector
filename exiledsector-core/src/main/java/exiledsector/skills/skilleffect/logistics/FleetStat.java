package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.ExiledSector;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.List;
import java.util.function.Function;

import static exiledsector.skills.skilleffect.logistics.FleetStat.Fleets.EVERY_FLEET;
import static exiledsector.skills.skilleffect.logistics.FleetStat.Fleets.PLAYER_FLEET_ONLY;
import static exiledsector.skills.skilleffect.logistics.FleetStat.Sign.WHILE_NEGATIVE;
import static exiledsector.skills.skilleffect.logistics.FleetStat.Sign.WHILE_NONZERO;
import static exiledsector.skills.skilleffect.logistics.FleetStat.Sign.WHILE_POSITIVE;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.alwaysCountingSensorStrength;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.coronaResistancePercent;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.fuelUsePerHullTypeReduction;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.moveSlowBurnLevelBonus;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.shroudedSensorProfilePercent;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.supplyUsePerHullTypeReduction;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.swarmSensorStrengthPercent;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.terrainMovementPenaltyPercent;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.transponderOffBurnLevelBonus;
import static exiledsector.skills.skilleffect.logistics.FleetWideEffects.transponderOffSensorProfilePercent;

enum FleetStat {

    ALWAYS_COUNTING_SENSOR_STRENGTH("sensorStrengthAlwaysCounts", "fleet.sensorStrengthAlwaysCounts",
            onFleet(FleetStat::sensorStrengthOf, StatBonus::modifyFlat, StatBonus::unmodifyFlat),
            EVERY_FLEET, WHILE_POSITIVE, (fleet, members) -> alwaysCountingSensorStrength(members)),
    MOVE_SLOW_BURN_LEVEL("moveSlowBurnLevel", "fleet.moveSlowBurnLevel",
            onFleet(FleetStat::moveSlowSpeedBonusOf, StatBonus::modifyFlat, StatBonus::unmodifyFlat),
            EVERY_FLEET, WHILE_POSITIVE, (fleet, members) -> moveSlowBurnLevelBonus(members)),
    TRANSPONDER_OFF_SENSOR_PROFILE("transponderOffSensorProfile", "fleet.transponderOffSensorProfile",
            onFleet(FleetStat::detectedRangeOf, StatBonus::modifyPercent, StatBonus::unmodifyPercent),
            EVERY_FLEET, WHILE_NEGATIVE, (fleet, members) -> fleet.isTransponderOn() ? 0f : transponderOffSensorProfilePercent(members)),
    TRANSPONDER_OFF_BURN_LEVEL("transponderOffBurnLevel", "fleet.transponderOffBurnLevel",
            onFleet(FleetStat::fleetwideMaxBurnOf, StatBonus::modifyFlat, StatBonus::unmodifyFlat),
            EVERY_FLEET, WHILE_POSITIVE, (fleet, members) -> fleet.isTransponderOn() ? 0f : transponderOffBurnLevelBonus(members)),
    CORONA_RESISTANCE("fleetCoronaResistance", "fleet.coronaResistance",
            onEveryMember(FleetStat::coronaEffectOf, FleetStat::modifyMultAsReduction, MutableStat::unmodifyMult),
            EVERY_FLEET, WHILE_POSITIVE, (fleet, members) -> coronaResistancePercent(members)),
    SWARM_SENSOR_STRENGTH("swarmSensorStrength", "fleet.swarmSensorStrength",
            onFleet(FleetStat::sensorStrengthOf, StatBonus::modifyPercent, StatBonus::unmodifyPercent),
            EVERY_FLEET, WHILE_POSITIVE, (fleet, members) -> swarmSensorStrengthPercent(members)),
    SHROUDED_SENSOR_PROFILE("shroudedSensorProfile", "fleet.shroudedSensorProfile",
            onFleet(FleetStat::detectedRangeOf, StatBonus::modifyPercent, StatBonus::unmodifyPercent),
            EVERY_FLEET, WHILE_NEGATIVE, (fleet, members) -> shroudedSensorProfilePercent(members)),
    TERRAIN_MOVEMENT_PENALTY("terrainMovementPenalty", "fleet.terrainMovementPenalty",
            onFleet(FleetStat::navigationPenaltyOf, FleetStat::modifyFlatAsFraction, MutableStat::unmodifyFlat),
            EVERY_FLEET, WHILE_NONZERO, (fleet, members) -> terrainMovementPenaltyPercent(members)),
    SUPPLY_USE_PER_HULL_TYPE("supplyUsePerHullType", "fleet.supplyUsePerHullType",
            onEveryMember(FleetStat::suppliesPerMonthOf, FleetStat::modifyPercentAsReduction, MutableStat::unmodifyPercent),
            PLAYER_FLEET_ONLY, WHILE_POSITIVE, (fleet, members) -> supplyUsePerHullTypeReduction(members)),
    FUEL_USE_PER_HULL_TYPE("fuelUsePerHullType", "fleet.fuelUsePerHullType",
            onEveryMember(FleetStat::fuelUseOf, FleetStat::modifyPercentAsReduction, StatBonus::unmodifyPercent),
            PLAYER_FLEET_ONLY, WHILE_POSITIVE, (fleet, members) -> fuelUsePerHullTypeReduction(members));

    private static final FleetStat[] IN_ORDER = values();

    private final String modId;
    private final String sourceKey;
    private final Target target;
    private final Fleets fleets;
    private final Sign sign;
    private final FleetTotal total;

    FleetStat(String modName, String sourceKey, Target target, Fleets fleets, Sign sign, FleetTotal total) {
        this.modId = ExiledSector.key(modName);
        this.sourceKey = sourceKey;
        this.target = target;
        this.fleets = fleets;
        this.sign = sign;
        this.total = total;
    }

    static void applyAll(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        for (FleetStat stat : IN_ORDER) {
            stat.apply(fleet, members);
        }
    }

    static void clearAll(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        for (FleetStat stat : IN_ORDER) {
            stat.clear(fleet, members);
        }
    }

    void apply(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        if (fleets.cover(fleet)) {
            set(fleet, members, total.of(fleet, members));
        }
    }

    void clear(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        if (fleets.cover(fleet)) {
            target.unmodify(fleet, members, modId);
        }
    }

    void set(CampaignFleetAPI fleet, List<FleetMemberAPI> members, float value) {
        if (sign.appliesTo(value)) {
            target.modify(fleet, members, modId, value, sourceKey);
        } else {
            target.unmodify(fleet, members, modId);
        }
    }

    String modId() {
        return modId;
    }

    enum Fleets {
        EVERY_FLEET,
        PLAYER_FLEET_ONLY;

        boolean cover(CampaignFleetAPI fleet) {
            return this == EVERY_FLEET || fleet.isPlayerFleet();
        }
    }

    enum Sign {
        WHILE_POSITIVE,
        WHILE_NEGATIVE,
        WHILE_NONZERO;

        boolean appliesTo(float value) {
            return switch (this) {
                case WHILE_POSITIVE -> value > 0f;
                case WHILE_NEGATIVE -> value < 0f;
                case WHILE_NONZERO -> value != 0f;
            };
        }
    }

    @FunctionalInterface
    private interface FleetTotal {
        float of(CampaignFleetAPI fleet, List<FleetMemberAPI> members);
    }

    @FunctionalInterface
    private interface Modify<S> {
        void modify(S stat, String modId, float value, String sourceText);
    }

    @FunctionalInterface
    private interface Unmodify<S> {
        void unmodify(S stat, String modId);
    }

    private interface Target {
        void modify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId, float value, String sourceKey);

        void unmodify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId);
    }

    private static <S> Target onFleet(Function<CampaignFleetAPI, S> statOf, Modify<S> modifyStat, Unmodify<S> unmodifyStat) {
        return new OnFleet<>(statOf, modifyStat, unmodifyStat);
    }

    private static <S> Target onEveryMember(Function<FleetMemberAPI, S> statOf, Modify<S> modifyStat, Unmodify<S> unmodifyStat) {
        return new OnEveryMember<>(statOf, modifyStat, unmodifyStat);
    }

    private record OnFleet<S>(Function<CampaignFleetAPI, S> statOf, Modify<S> modifyStat, Unmodify<S> unmodifyStat)
            implements Target {

        @Override
        public void modify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId, float value, String sourceKey) {
            S stat = statOf.apply(fleet);
            if (stat != null) {
                modifyStat.modify(stat, modId, value, Translation.gameText(sourceKey));
            }
        }

        @Override
        public void unmodify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId) {
            S stat = statOf.apply(fleet);
            if (stat != null) {
                unmodifyStat.unmodify(stat, modId);
            }
        }
    }

    private record OnEveryMember<S>(Function<FleetMemberAPI, S> statOf, Modify<S> modifyStat, Unmodify<S> unmodifyStat)
            implements Target {

        @Override
        public void modify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId, float value, String sourceKey) {
            String sourceText = Translation.gameText(sourceKey);
            for (FleetMemberAPI member : members) {
                modifyStat.modify(statOf.apply(member), modId, value, sourceText);
            }
        }

        @Override
        public void unmodify(CampaignFleetAPI fleet, List<FleetMemberAPI> members, String modId) {
            for (FleetMemberAPI member : members) {
                unmodifyStat.unmodify(statOf.apply(member), modId);
            }
        }
    }

    private static StatBonus sensorStrengthOf(CampaignFleetAPI fleet) {
        MutableFleetStatsAPI fleetStats = fleet.getStats();
        return fleetStats == null ? null : fleetStats.getSensorStrengthMod();
    }

    private static StatBonus moveSlowSpeedBonusOf(CampaignFleetAPI fleet) {
        MutableFleetStatsAPI fleetStats = fleet.getStats();
        DynamicStatsAPI fleetDynamic = fleetStats == null ? null : fleetStats.getDynamic();
        return fleetDynamic == null ? null : fleetDynamic.getMod(Stats.MOVE_SLOW_SPEED_BONUS_MOD);
    }

    private static StatBonus detectedRangeOf(CampaignFleetAPI fleet) {
        MutableFleetStatsAPI fleetStats = fleet.getStats();
        return fleetStats == null ? null : fleetStats.getDetectedRangeMod();
    }

    private static StatBonus fleetwideMaxBurnOf(CampaignFleetAPI fleet) {
        MutableFleetStatsAPI fleetStats = fleet.getStats();
        return fleetStats == null ? null : fleetStats.getFleetwideMaxBurnMod();
    }

    private static MutableStat navigationPenaltyOf(CampaignFleetAPI fleet) {
        MutableCharacterStatsAPI commanderStats = fleet.getCommanderStats();
        DynamicStatsAPI commanderDynamic = commanderStats == null ? null : commanderStats.getDynamic();
        return commanderDynamic == null ? null : commanderDynamic.getStat(Stats.NAVIGATION_PENALTY_MULT);
    }

    private static MutableStat coronaEffectOf(FleetMemberAPI member) {
        return member.getStats().getDynamic().getStat(Stats.CORONA_EFFECT_MULT);
    }

    private static MutableStat suppliesPerMonthOf(FleetMemberAPI member) {
        return member.getStats().getSuppliesPerMonth();
    }

    private static StatBonus fuelUseOf(FleetMemberAPI member) {
        return member.getStats().getFuelUseMod();
    }

    private static void modifyFlatAsFraction(MutableStat stat, String modId, float percent, String sourceText) {
        stat.modifyFlat(modId, percent / 100f, sourceText);
    }

    private static void modifyMultAsReduction(MutableStat stat, String modId, float reductionPercent, String sourceText) {
        stat.modifyMult(modId, SkillEffectSupport.reductionMult(reductionPercent), sourceText);
    }

    private static void modifyPercentAsReduction(MutableStat stat, String modId, float reductionPercent, String sourceText) {
        stat.modifyPercent(modId, -reductionPercent, sourceText);
    }

    private static void modifyPercentAsReduction(StatBonus bonus, String modId, float reductionPercent, String sourceText) {
        bonus.modifyPercent(modId, -reductionPercent, sourceText);
    }
}
