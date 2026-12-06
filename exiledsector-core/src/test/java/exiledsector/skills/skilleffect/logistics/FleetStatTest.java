package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.skilleffect.logistics.FleetStat.FUEL_USE_PER_HULL_TYPE;
import static exiledsector.skills.skilleffect.logistics.FleetStat.SHROUDED_SENSOR_PROFILE;
import static exiledsector.skills.skilleffect.logistics.FleetStat.SUPPLY_USE_PER_HULL_TYPE;
import static exiledsector.skills.skilleffect.logistics.FleetStat.TERRAIN_MOVEMENT_PENALTY;
import static exiledsector.skills.skilleffect.logistics.FleetStat.TRANSPONDER_OFF_SENSOR_PROFILE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FleetStatTest {

    private static final float EPSILON = 1e-4f;
    private static final float MAGNITUDE = 5f;
    private static final Set<FleetStat> APPLY_WHILE_NEGATIVE = EnumSet.of(TRANSPONDER_OFF_SENSOR_PROFILE, SHROUDED_SENSOR_PROFILE);
    private static final Set<FleetStat> APPLY_WHILE_NONZERO = EnumSet.of(TERRAIN_MOVEMENT_PENALTY);
    private static final Set<FleetStat> PLAYER_FLEET_ONLY = EnumSet.of(SUPPLY_USE_PER_HULL_TYPE, FUEL_USE_PER_HULL_TYPE);

    private final StatBonus sensorStrength = new StatBonus();
    private final StatBonus detectedRange = new StatBonus();
    private final StatBonus fleetwideMaxBurn = new StatBonus();
    private final StatBonus moveSlowSpeed = new StatBonus();
    private final MutableStat navigationPenalty = new MutableStat(1f);
    private final MutableStat coronaEffect = new MutableStat(1f);
    private final MutableStat suppliesPerMonth = new MutableStat(10f);
    private final StatBonus fuelUse = new StatBonus();
    private final List<FleetMemberAPI> members = List.of(member());

    private FleetMemberAPI member() {
        FleetMemberAPI member = mock(FleetMemberAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(member.getStats().getDynamic().getStat(Stats.CORONA_EFFECT_MULT)).thenReturn(coronaEffect);
        when(member.getStats().getSuppliesPerMonth()).thenReturn(suppliesPerMonth);
        when(member.getStats().getFuelUseMod()).thenReturn(fuelUse);
        return member;
    }

    private CampaignFleetAPI fleet(boolean playerFleet) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(fleet.isPlayerFleet()).thenReturn(playerFleet);
        when(fleet.getStats().getSensorStrengthMod()).thenReturn(sensorStrength);
        when(fleet.getStats().getDetectedRangeMod()).thenReturn(detectedRange);
        when(fleet.getStats().getFleetwideMaxBurnMod()).thenReturn(fleetwideMaxBurn);
        when(fleet.getStats().getDynamic().getMod(Stats.MOVE_SLOW_SPEED_BONUS_MOD)).thenReturn(moveSlowSpeed);
        when(fleet.getCommanderStats().getDynamic().getStat(Stats.NAVIGATION_PENALTY_MULT)).thenReturn(navigationPenalty);
        return fleet;
    }

    private static float applyingValue(FleetStat stat) {
        return APPLY_WHILE_NEGATIVE.contains(stat) ? -MAGNITUDE : MAGNITUDE;
    }

    private void setEveryStat(CampaignFleetAPI fleet) {
        for (FleetStat stat : FleetStat.values()) {
            stat.set(fleet, members, applyingValue(stat));
        }
    }

    private static final Map<FleetStat, String> MOD_IDS = Map.of(
            FleetStat.ALWAYS_COUNTING_SENSOR_STRENGTH, "exiledSector_sensorStrengthAlwaysCounts",
            FleetStat.MOVE_SLOW_BURN_LEVEL, "exiledSector_moveSlowBurnLevel",
            TRANSPONDER_OFF_SENSOR_PROFILE, "exiledSector_transponderOffSensorProfile",
            FleetStat.TRANSPONDER_OFF_BURN_LEVEL, "exiledSector_transponderOffBurnLevel",
            FleetStat.CORONA_RESISTANCE, "exiledSector_fleetCoronaResistance",
            FleetStat.SWARM_SENSOR_STRENGTH, "exiledSector_swarmSensorStrength",
            SHROUDED_SENSOR_PROFILE, "exiledSector_shroudedSensorProfile",
            TERRAIN_MOVEMENT_PENALTY, "exiledSector_terrainMovementPenalty",
            SUPPLY_USE_PER_HULL_TYPE, "exiledSector_supplyUsePerHullType",
            FUEL_USE_PER_HULL_TYPE, "exiledSector_fuelUsePerHullType");

    private boolean held(FleetStat stat) {
        String modId = MOD_IDS.get(stat);
        for (StatBonus bonus : List.of(sensorStrength, detectedRange, fleetwideMaxBurn, moveSlowSpeed, fuelUse)) {
            if (bonus.getFlatBonuses().containsKey(modId) || bonus.getPercentBonuses().containsKey(modId)
                    || bonus.getMultBonuses().containsKey(modId)) {
                return true;
            }
        }
        for (MutableStat mutableStat : List.of(navigationPenalty, coronaEffect, suppliesPerMonth)) {
            if (mutableStat.getFlatMods().containsKey(modId) || mutableStat.getPercentMods().containsKey(modId)
                    || mutableStat.getMultMods().containsKey(modId)) {
                return true;
            }
        }
        return false;
    }

    private static void assertModifier(float expected, Map<String, MutableStat.StatMod> modifiers, String modId) {
        assertTrue(modifiers.containsKey(modId), modId);
        assertEquals(expected, modifiers.get(modId).getValue(), EPSILON, modId);
    }

    @Test
    void everyStatWritesItsOwnModifierOnItsOwnStat() {
        setEveryStat(fleet(true));

        assertModifier(5f, sensorStrength.getFlatBonuses(), "exiledSector_sensorStrengthAlwaysCounts");
        assertModifier(5f, moveSlowSpeed.getFlatBonuses(), "exiledSector_moveSlowBurnLevel");
        assertModifier(-5f, detectedRange.getPercentBonuses(), "exiledSector_transponderOffSensorProfile");
        assertModifier(5f, fleetwideMaxBurn.getFlatBonuses(), "exiledSector_transponderOffBurnLevel");
        assertModifier(0.95f, coronaEffect.getMultMods(), "exiledSector_fleetCoronaResistance");
        assertModifier(5f, sensorStrength.getPercentBonuses(), "exiledSector_swarmSensorStrength");
        assertModifier(-5f, detectedRange.getPercentBonuses(), "exiledSector_shroudedSensorProfile");
        assertModifier(0.05f, navigationPenalty.getFlatMods(), "exiledSector_terrainMovementPenalty");
        assertModifier(-5f, suppliesPerMonth.getPercentMods(), "exiledSector_supplyUsePerHullType");
        assertModifier(-5f, fuelUse.getPercentBonuses(), "exiledSector_fuelUsePerHullType");
    }

    @Test
    void aValueOfTheWrongSignOrZeroClearsTheModifier() {
        CampaignFleetAPI fleet = fleet(true);
        for (FleetStat stat : FleetStat.values()) {
            stat.set(fleet, members, applyingValue(stat));
            assertTrue(held(stat), stat.name());

            stat.set(fleet, members, -applyingValue(stat));
            assertEquals(APPLY_WHILE_NONZERO.contains(stat), held(stat), stat.name());

            stat.set(fleet, members, 0f);
            assertFalse(held(stat), stat.name());
        }
    }

    @Test
    void clearingTheFleetRemovesEveryStat() {
        CampaignFleetAPI fleet = fleet(true);
        setEveryStat(fleet);
        for (FleetStat stat : FleetStat.values()) {
            assertTrue(held(stat), stat.name());
        }

        FleetWideEffects.clearFleetSyncEffects(fleet, members);

        for (FleetStat stat : FleetStat.values()) {
            assertFalse(held(stat), stat.name());
        }
    }

    @Test
    void clearingAnotherFleetLeavesThePlayerOnlyStatsAlone() {
        setEveryStat(fleet(true));

        FleetWideEffects.clearFleetSyncEffects(fleet(false), members);

        for (FleetStat stat : FleetStat.values()) {
            assertEquals(PLAYER_FLEET_ONLY.contains(stat), held(stat), stat.name());
        }
    }
}
