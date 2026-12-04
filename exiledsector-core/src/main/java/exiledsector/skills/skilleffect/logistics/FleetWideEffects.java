package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.hullmods.PhaseField;
import exiledsector.ExiledSector;
import exiledsector.FleetMembers;
import exiledsector.PlayerFleet;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.shipsystem.FragmentSwarms;
import exiledsector.skills.skilleffect.special.ShroudedCount;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.StatMods;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class FleetWideEffects {

    static final String POST_BATTLE_SALVAGE_CONTRIBUTION_KEY = "exiledSector_postBattleSalvageContribution";
    static final String PHASE_FIELD_CONTRIBUTION_KEY = "exiledSector_phaseFieldContributionPercent";
    static final String SENSOR_STRENGTH_ALWAYS_COUNTS_KEY = "exiledSector_sensorStrengthAlwaysCountsFlag";
    static final String MOVE_SLOW_BURN_LEVEL_KEY = "exiledSector_moveSlowBurnLevelContribution";
    static final float MAX_MOVE_SLOW_BURN_LEVEL_BONUS = 6f;
    static final String TRANSPONDER_OFF_SENSOR_PROFILE_KEY = "exiledSector_transponderOffSensorProfileContribution";
    static final float MAX_TRANSPONDER_OFF_SENSOR_PROFILE_REDUCTION = 30f;
    static final String TRANSPONDER_OFF_BURN_LEVEL_KEY = "exiledSector_transponderOffBurnLevelContribution";
    static final String CORONA_RESISTANCE_CONTRIBUTION_KEY = "exiledSector_fleetCoronaResistanceContribution";
    static final float MAX_CORONA_RESISTANCE_PERCENT = 100f;
    static final String MOVE_SLOW_SUPPLY_USE_KEY = "exiledSector_moveSlowSupplyUseContribution";
    private static final String MOVE_SLOW_SUPPLY_USE_MEMBER_MOD = "moveSlowSupplyUse";
    static final String SUPPLY_USE_PER_HULL_TYPE_KEY = "exiledSector_supplyUsePerHullTypeContribution";
    static final float MAX_SUPPLY_USE_PER_HULL_TYPE_REDUCTION = 15f;
    static final String FUEL_USE_PER_HULL_TYPE_KEY = "exiledSector_fuelUsePerHullTypeContribution";
    static final float MAX_FUEL_USE_PER_HULL_TYPE_REDUCTION = 5f;
    static final String HALF_FUELED_FUEL_USE_KEY = "exiledSector_halfFueledFuelUseContribution";
    static final float HALF_FUELED_SHARE = 0.5f;
    private static final String HALF_FUELED_FUEL_USE_MEMBER_MOD = "halfFueledFuelUse";
    static final String SWARM_SENSOR_STRENGTH_KEY = "exiledSector_swarmSensorStrengthPercent";
    static final String SHROUDED_SENSOR_PROFILE_KEY = "exiledSector_shroudedSensorProfilePercent";
    static final float MAX_SHROUDED_SENSOR_PROFILE_REDUCTION = 30f;
    static final String TERRAIN_MOVEMENT_PENALTY_KEY = "exiledSector_terrainMovementPenaltyContribution";
    static final float MAX_TERRAIN_MOVEMENT_PENALTY_REDUCTION_PERCENT = 50f;
    private static final String MAX_SENSOR_SHIPS_SETTING = "maxSensorShips";
    private static final int DEFAULT_MAX_SENSOR_SHIPS = 5;
    private static final String POST_BATTLE_SALVAGE_FLEET_MOD = "postBattleSalvage";
    private static final String EXTENDED_PHASE_FIELD_FLEET_MOD = "extendedPhaseField";

    private static boolean phaseFieldStale = true;
    private static Boolean lastTransponderOn;

    private FleetWideEffects() {
    }

    public static void recomputeSalvageBonus(Set<String> departingMemberIds) {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet == null) {
            return;
        }
        List<FleetMemberAPI> stayingMembers = FleetMembers.of(playerFleet).stream()
                .filter(member -> !departingMemberIds.contains(member.getId())).toList();
        float totalPercent = FleetContributions.sum(stayingMembers, POST_BATTLE_SALVAGE_CONTRIBUTION_KEY);
        playerFleet.getStats().getDynamic().getStat(Stats.BATTLE_SALVAGE_MULT_FLEET)
                .modifyFlat(ExiledSector.key(POST_BATTLE_SALVAGE_FLEET_MOD), totalPercent / 100f);
    }

    public static void applyFleetSyncEffects(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        FleetStat.applyAll(fleet, members);
        TowLines.apply(members);
    }

    public static void clearFleetSyncEffects(CampaignFleetAPI fleet, List<FleetMemberAPI> members) {
        FleetStat.clearAll(fleet, members);
        TowLines.clear(members);
    }

    static float alwaysCountingSensorStrength(List<FleetMemberAPI> members) {
        return anyAlwaysCounts(members) ? leftOutAlwaysCountingStrength(members) : 0f;
    }

    static float moveSlowBurnLevelBonus(List<FleetMemberAPI> members) {
        return Math.min(MAX_MOVE_SLOW_BURN_LEVEL_BONUS, FleetContributions.sum(members, MOVE_SLOW_BURN_LEVEL_KEY));
    }

    static float transponderOffSensorProfilePercent(List<FleetMemberAPI> members) {
        float percent = FleetContributions.sum(members, TRANSPONDER_OFF_SENSOR_PROFILE_KEY);
        return Math.max(-MAX_TRANSPONDER_OFF_SENSOR_PROFILE_REDUCTION, Math.min(0f, percent));
    }

    static float transponderOffBurnLevelBonus(List<FleetMemberAPI> members) {
        return FleetContributions.largestPositive(members, TRANSPONDER_OFF_BURN_LEVEL_KEY);
    }

    static float coronaResistancePercent(List<FleetMemberAPI> members) {
        return Math.min(MAX_CORONA_RESISTANCE_PERCENT, FleetContributions.sum(members, CORONA_RESISTANCE_CONTRIBUTION_KEY));
    }

    public static void applyPlayerFleetConditions(CampaignFleetAPI fleet, boolean slowMoving, boolean halfFueled) {
        if (fleet == null || fleet.getFleetData() == null) {
            return;
        }
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        setMoveSlowSupplyUse(members, slowMoving ? strongestMoveSlowSupplyUse(members) : 0f);
        if (fleet.isPlayerFleet() && fleet.getCargo() != null) {
            setHalfFueledFuelUse(members, halfFueled);
        }
    }

    private static void setMoveSlowSupplyUse(List<FleetMemberAPI> members, float percent) {
        String modId = ExiledSector.key(MOVE_SLOW_SUPPLY_USE_MEMBER_MOD);
        String source = percent != 0f ? Translation.gameText("fleet.moveSlowSupplyUse") : null;
        for (FleetMemberAPI member : members) {
            StatMods.setMult(member.getStats().getSuppliesPerMonth(), modId, SkillEffectSupport.multFrom(percent), source);
        }
    }

    static float strongestMoveSlowSupplyUse(List<FleetMemberAPI> members) {
        return SkillEffect.addedMultiplier(FleetContributions.largestMagnitude(members, MOVE_SLOW_SUPPLY_USE_KEY));
    }

    static float supplyUsePerHullTypeReduction(List<FleetMemberAPI> members) {
        return perHullTypeReduction(members, SUPPLY_USE_PER_HULL_TYPE_KEY, MAX_SUPPLY_USE_PER_HULL_TYPE_REDUCTION);
    }

    static float fuelUsePerHullTypeReduction(List<FleetMemberAPI> members) {
        return perHullTypeReduction(members, FUEL_USE_PER_HULL_TYPE_KEY, MAX_FUEL_USE_PER_HULL_TYPE_REDUCTION);
    }

    private static float perHullTypeReduction(List<FleetMemberAPI> members, String contributionKey, float maxReduction) {
        float percentPerHullType = FleetContributions.sum(members, contributionKey);
        if (percentPerHullType <= 0f) {
            return 0f;
        }
        return Math.min(maxReduction, percentPerHullType * activeHullTypes(members));
    }

    private static int activeHullTypes(List<FleetMemberAPI> members) {
        Set<String> baseHullIds = new HashSet<>();
        for (FleetMemberAPI member : members) {
            if (!member.isMothballed() && member.getHullSpec() != null) {
                baseHullIds.add(member.getHullSpec().getBaseHullId());
            }
        }
        return baseHullIds.size();
    }

    private static void setHalfFueledFuelUse(List<FleetMemberAPI> members, boolean halfFueled) {
        String modId = ExiledSector.key(HALF_FUELED_FUEL_USE_MEMBER_MOD);
        String source = halfFueled ? Translation.gameText("fleet.halfFueledFuelUse") : null;
        for (FleetMemberAPI member : members) {
            float percent = halfFueled ? member.getStats().getDynamic().getValue(HALF_FUELED_FUEL_USE_KEY, 0f) : 0f;
            StatMods.setPercent(member.getStats().getFuelUseMod(), modId, -Math.max(0f, percent), source);
        }
    }

    public static boolean isHalfFueled(CampaignFleetAPI fleet) {
        return fleet.getCargo() != null && isHalfFueled(fleet.getCargo().getFuel(), fleet.getCargo().getMaxFuel());
    }

    static boolean isHalfFueled(float fuel, float maxFuel) {
        return maxFuel > 0f && fuel >= maxFuel * HALF_FUELED_SHARE;
    }

    static float swarmSensorStrengthPercent(List<FleetMemberAPI> members) {
        int swarms = 0;
        for (FleetMemberAPI member : members) {
            if (!member.isMothballed() && FragmentSwarms.hasSwarmHullMod(member.getVariant())) {
                swarms++;
            }
        }
        return swarms == 0 ? 0f : FleetContributions.largestPositive(members, SWARM_SENSOR_STRENGTH_KEY) * swarms;
    }

    static float shroudedSensorProfilePercent(List<FleetMemberAPI> members) {
        return shroudedSensorProfilePercent(members, FleetWideEffects::isShrouded);
    }

    static float shroudedSensorProfilePercent(List<FleetMemberAPI> members, Predicate<FleetMemberAPI> shrouded) {
        float percentPerShip = Math.min(0f, FleetContributions.largestMagnitude(members, SHROUDED_SENSOR_PROFILE_KEY));
        if (percentPerShip == 0f) {
            return 0f;
        }
        int shroudedShips = 0;
        for (FleetMemberAPI member : members) {
            if (!member.isMothballed() && shrouded.test(member)) {
                shroudedShips++;
            }
        }
        if (shroudedShips == 0) {
            return 0f;
        }
        return Math.max(-MAX_SHROUDED_SENSOR_PROFILE_REDUCTION, percentPerShip * shroudedShips);
    }

    private static boolean isShrouded(FleetMemberAPI member) {
        return ShroudedCount.of(member, member.getVariant()) > 0;
    }

    static float terrainMovementPenaltyPercent(List<FleetMemberAPI> members) {
        return Math.max(-MAX_TERRAIN_MOVEMENT_PENALTY_REDUCTION_PERCENT, FleetContributions.sum(members, TERRAIN_MOVEMENT_PENALTY_KEY));
    }

    private static boolean alwaysCounts(FleetMemberAPI member) {
        return !member.isMothballed() && member.getStats().getDynamic().getValue(SENSOR_STRENGTH_ALWAYS_COUNTS_KEY, 0f) > 0f;
    }

    private static boolean anyAlwaysCounts(List<FleetMemberAPI> members) {
        for (FleetMemberAPI member : members) {
            if (alwaysCounts(member)) {
                return true;
            }
        }
        return false;
    }

    private static float leftOutAlwaysCountingStrength(List<FleetMemberAPI> members) {
        float[] strengths = new float[members.size()];
        boolean[] alwaysCounts = new boolean[members.size()];
        for (int i = 0; i < members.size(); i++) {
            FleetMemberAPI member = members.get(i);
            if (!member.isMothballed()) {
                strengths[i] = Math.round(member.getStats().getSensorStrength().getModifiedValue());
                alwaysCounts[i] = alwaysCounts(member);
            }
        }
        return strengthLeftOutOfTheTop(strengths, alwaysCounts, maxSensorShips());
    }

    static float strengthLeftOutOfTheTop(float[] strengths, boolean[] alwaysCounts, int counted) {
        List<Integer> order = new ArrayList<>(strengths.length);
        for (int i = 0; i < strengths.length; i++) {
            order.add(i);
        }
        order.sort((a, b) -> strengths[a] != strengths[b]
                ? Float.compare(strengths[b], strengths[a])
                : Boolean.compare(alwaysCounts[a], alwaysCounts[b]));
        float extra = 0f;
        for (int rank = counted; rank < order.size(); rank++) {
            int index = order.get(rank);
            if (alwaysCounts[index]) {
                extra += strengths[index];
            }
        }
        return extra;
    }

    private static int maxSensorShips() {
        try {
            return Global.getSettings().getInt(MAX_SENSOR_SHIPS_SETTING);
        } catch (RuntimeException e) {
            return DEFAULT_MAX_SENSOR_SHIPS;
        }
    }

    public static void markPhaseFieldStale() {
        phaseFieldStale = true;
    }

    public static void recomputeExtendedPhaseFieldIfStale() {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (playerFleet == null) {
            return;
        }
        boolean transponderOn = playerFleet.isTransponderOn();
        boolean vanillaFieldReapplied = playerFleet.getStats().getDetectedRangeMod().getMultBonus(PhaseField.MOD_KEY) != null;
        if (!phaseFieldStale && !vanillaFieldReapplied && Boolean.valueOf(transponderOn).equals(lastTransponderOn)) {
            return;
        }
        phaseFieldStale = false;
        lastTransponderOn = transponderOn;
        recomputeExtendedPhaseField(playerFleet);
        applyTransponderOffEffects(playerFleet);
    }

    private static void applyTransponderOffEffects(CampaignFleetAPI playerFleet) {
        if (playerFleet.getFleetData() == null) {
            return;
        }
        List<FleetMemberAPI> members = playerFleet.isTransponderOn() ? List.of() : playerFleet.getFleetData().getMembersListCopy();
        FleetStat.TRANSPONDER_OFF_SENSOR_PROFILE.apply(playerFleet, members);
        FleetStat.TRANSPONDER_OFF_BURN_LEVEL.apply(playerFleet, members);
    }

    private static void recomputeExtendedPhaseField(CampaignFleetAPI playerFleet) {
        playerFleet.getStats().getDetectedRangeMod().unmodifyMult(PhaseField.MOD_KEY);

        if (playerFleet.isTransponderOn()) {
            playerFleet.getStats().getDetectedRangeMod().unmodifyMult(ExiledSector.key(EXTENDED_PHASE_FIELD_FLEET_MOD));
            return;
        }

        List<FleetMemberAPI> members = playerFleet.getFleetData().getMembersListCopy();
        float[] profiles = new float[members.size()];
        List<Float> phaseSensorValues = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            FleetMemberAPI member = members.get(i);
            profiles[i] = member.getStats().getSensorProfile().getModifiedValue();
            Float contribution = phaseSensorContribution(member);
            if (contribution != null) {
                phaseSensorValues.add(contribution);
            }
        }

        if (phaseSensorValues.isEmpty()) {
            playerFleet.getStats().getDetectedRangeMod().unmodifyMult(ExiledSector.key(EXTENDED_PHASE_FIELD_FLEET_MOD));
            return;
        }

        float[] phaseSensors = new float[phaseSensorValues.size()];
        for (int i = 0; i < phaseSensorValues.size(); i++) {
            phaseSensors[i] = phaseSensorValues.get(i);
        }

        int topShips = maxSensorShips();
        float totalProfile = PhaseField.getTopKValuesSum(profiles, topShips);
        float totalPhaseSensors = PhaseField.getTopKValuesSum(phaseSensors, topShips);
        float total = Math.max(totalProfile + totalPhaseSensors, 1f);
        float mult = Math.max(PhaseField.MIN_FIELD_MULT, Math.min(1f, totalProfile / total));

        playerFleet.getStats().getDetectedRangeMod()
                .modifyMult(ExiledSector.key(EXTENDED_PHASE_FIELD_FLEET_MOD), mult, Translation.gameText("modifier.phaseSensorNetworks"));
    }

    private static Float phaseSensorContribution(FleetMemberAPI member) {
        if (member.isMothballed() || member.getRepairTracker().getCR() < PhaseField.MIN_CR) {
            return null;
        }
        if (member.getVariant().hasHullMod("phasefield")) {
            return member.getStats().getSensorStrength().getModifiedValue();
        }
        float contributionPercent = member.getStats().getDynamic().getValue(PHASE_FIELD_CONTRIBUTION_KEY, 0f);
        if (contributionPercent <= 0f) {
            return null;
        }
        return member.getStats().getSensorStrength().getModifiedValue() * contributionPercent / 100f;
    }
}
