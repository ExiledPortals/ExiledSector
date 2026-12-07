package exiledsector.skills.skilleffect.logistics;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Answers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FleetWideTotalsTest {

    private static final float EPSILON = 1e-4f;
    private static final String OTHER_KEY = "exiledSector_someOtherContribution";
    private static final float IGNORED_CONTRIBUTION = 1000f;
    private static final int SHIPS_PAST_EVERY_CAP = 12;

    private static final String TRANSPONDER_OFF_SENSOR_PROFILE_MOD_ID = ExiledSector.key("transponderOffSensorProfile");
    private static final String TRANSPONDER_OFF_BURN_LEVEL_MOD_ID = ExiledSector.key("transponderOffBurnLevel");

    private static int nextHullId;

    private static FleetMemberAPI member(String contributionKey, float contribution, boolean mothballed) {
        FleetMemberAPI member = FleetContributors.member(contributionKey, contribution, mothballed);
        when(member.getHullSpec().getBaseHullId()).thenReturn("hull_" + nextHullId++);
        return member;
    }

    static Stream<Arguments> totalsUnderTheirCaps() {
        return Stream.of(
                Arguments.of("move slow burn level adds up", FleetWideEffects.MOVE_SLOW_BURN_LEVEL_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::moveSlowBurnLevelBonus, 1f, 2f, 3f),
                Arguments.of("transponder off sensor profile adds up", FleetWideEffects.TRANSPONDER_OFF_SENSOR_PROFILE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::transponderOffSensorProfilePercent, -10f, -5f, -15f),
                Arguments.of("transponder off burn level takes the largest", FleetWideEffects.TRANSPONDER_OFF_BURN_LEVEL_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::transponderOffBurnLevelBonus, 1f, 2f, 2f),
                Arguments.of("terrain movement penalty adds up", FleetWideEffects.TERRAIN_MOVEMENT_PENALTY_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::terrainMovementPenaltyPercent, -5f, -5f, -10f),
                Arguments.of("corona resistance adds up", FleetWideEffects.CORONA_RESISTANCE_CONTRIBUTION_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::coronaResistancePercent, 5f, 5f, 10f),
                Arguments.of("recovery d-mod avoidance adds up", RecoveryDModAvoidance.CHANCE_PERCENT_KEY,
                        (Function<List<FleetMemberAPI>, Float>) RecoveryDModAvoidance::chancePercent, 5f, 5f, 10f),
                Arguments.of("black hole hull items add up", BlackHoleSalvage.HULL_ITEM_PERCENT_KEY,
                        (Function<List<FleetMemberAPI>, Float>) BlackHoleSalvage::hullItemPercent, 5f, 5f, 10f),
                Arguments.of("move slow supply use takes the strongest", FleetWideEffects.MOVE_SLOW_SUPPLY_USE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::strongestMoveSlowSupplyUse, -3f, -5f, -5f),
                Arguments.of("supply use counts every active hull type", FleetWideEffects.SUPPLY_USE_PER_HULL_TYPE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::supplyUsePerHullTypeReduction, 1f, 1f, 2f * 3f),
                Arguments.of("fuel use counts every active hull type", FleetWideEffects.FUEL_USE_PER_HULL_TYPE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::fuelUsePerHullTypeReduction, 0.5f, 0.5f, 1f * 3f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("totalsUnderTheirCaps")
    void eachTotalReadsItsOwnKeyFromActiveShipsOnly(String total, String contributionKey, Function<List<FleetMemberAPI>, Float> fleetTotal,
                                                    float firstContribution, float secondContribution, float expected) {
        List<FleetMemberAPI> members = List.of(member(contributionKey, firstContribution, false), member(contributionKey, secondContribution, false),
                member(contributionKey, IGNORED_CONTRIBUTION * Math.signum(firstContribution), true), member(OTHER_KEY, IGNORED_CONTRIBUTION, false));

        assertEquals(expected, fleetTotal.apply(members), EPSILON);
    }

    static Stream<Arguments> cappedTotals() {
        return Stream.of(
                Arguments.of("move slow burn level", FleetWideEffects.MOVE_SLOW_BURN_LEVEL_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::moveSlowBurnLevelBonus, 1f,
                        FleetWideEffects.MAX_MOVE_SLOW_BURN_LEVEL_BONUS),
                Arguments.of("transponder off sensor profile", FleetWideEffects.TRANSPONDER_OFF_SENSOR_PROFILE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::transponderOffSensorProfilePercent, -10f,
                        -FleetWideEffects.MAX_TRANSPONDER_OFF_SENSOR_PROFILE_REDUCTION),
                Arguments.of("terrain movement penalty", FleetWideEffects.TERRAIN_MOVEMENT_PENALTY_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::terrainMovementPenaltyPercent, -20f,
                        -FleetWideEffects.MAX_TERRAIN_MOVEMENT_PENALTY_REDUCTION_PERCENT),
                Arguments.of("corona resistance", FleetWideEffects.CORONA_RESISTANCE_CONTRIBUTION_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::coronaResistancePercent, 60f,
                        FleetWideEffects.MAX_CORONA_RESISTANCE_PERCENT),
                Arguments.of("recovery d-mod avoidance", RecoveryDModAvoidance.CHANCE_PERCENT_KEY,
                        (Function<List<FleetMemberAPI>, Float>) RecoveryDModAvoidance::chancePercent, 5f,
                        RecoveryDModAvoidance.MAX_CHANCE_PERCENT),
                Arguments.of("supply use per hull type", FleetWideEffects.SUPPLY_USE_PER_HULL_TYPE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::supplyUsePerHullTypeReduction, 3f,
                        FleetWideEffects.MAX_SUPPLY_USE_PER_HULL_TYPE_REDUCTION),
                Arguments.of("fuel use per hull type", FleetWideEffects.FUEL_USE_PER_HULL_TYPE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) FleetWideEffects::fuelUsePerHullTypeReduction, 1f,
                        FleetWideEffects.MAX_FUEL_USE_PER_HULL_TYPE_REDUCTION),
                Arguments.of("shrouded sensor profile", FleetWideEffects.SHROUDED_SENSOR_PROFILE_KEY,
                        (Function<List<FleetMemberAPI>, Float>) members -> FleetWideEffects.shroudedSensorProfilePercent(members, member -> true),
                        -3f, -FleetWideEffects.MAX_SHROUDED_SENSOR_PROFILE_REDUCTION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cappedTotals")
    void eachTotalStopsAtItsCap(String total, String contributionKey, Function<List<FleetMemberAPI>, Float> fleetTotal,
                                float contributionPerShip, float signedCap) {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int ship = 0; ship < SHIPS_PAST_EVERY_CAP; ship++) {
            members.add(member(contributionKey, contributionPerShip, false));
        }

        assertEquals(signedCap, fleetTotal.apply(members), EPSILON);
    }

    private static CampaignFleetAPI fleet(boolean transponderOn, StatBonus detectedRange, StatBonus fleetwideMaxBurn) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(fleet.isTransponderOn()).thenReturn(transponderOn);
        when(fleet.getStats().getDetectedRangeMod()).thenReturn(detectedRange);
        when(fleet.getStats().getFleetwideMaxBurnMod()).thenReturn(fleetwideMaxBurn);
        return fleet;
    }

    static Stream<Arguments> transponderOffStats() {
        return Stream.of(
                Arguments.of(FleetStat.TRANSPONDER_OFF_SENSOR_PROFILE, FleetWideEffects.TRANSPONDER_OFF_SENSOR_PROFILE_KEY, -10f,
                        (Function<StatBonus, MutableStat.StatMod>) bonus -> bonus.getPercentBonus(TRANSPONDER_OFF_SENSOR_PROFILE_MOD_ID),
                        (Function<CampaignFleetAPI, StatBonus>) fleet -> fleet.getStats().getDetectedRangeMod()),
                Arguments.of(FleetStat.TRANSPONDER_OFF_BURN_LEVEL, FleetWideEffects.TRANSPONDER_OFF_BURN_LEVEL_KEY, 1f,
                        (Function<StatBonus, MutableStat.StatMod>) bonus -> bonus.getFlatBonus(TRANSPONDER_OFF_BURN_LEVEL_MOD_ID),
                        (Function<CampaignFleetAPI, StatBonus>) fleet -> fleet.getStats().getFleetwideMaxBurnMod()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("transponderOffStats")
    void transponderOffStatsApplyOnlyWhileTheTransponderIsOff(FleetStat stat, String contributionKey, float contribution,
                                                              Function<StatBonus, MutableStat.StatMod> modifierOn,
                                                              Function<CampaignFleetAPI, StatBonus> fleetStat) {
        CampaignFleetAPI dark = fleet(false, new StatBonus(), new StatBonus());
        CampaignFleetAPI lit = fleet(true, new StatBonus(), new StatBonus());
        List<FleetMemberAPI> members = List.of(member(contributionKey, contribution, false));
        stat.apply(dark, members);
        lit.getStats().getDetectedRangeMod().modifyPercent(TRANSPONDER_OFF_SENSOR_PROFILE_MOD_ID, -10f);
        lit.getStats().getFleetwideMaxBurnMod().modifyFlat(TRANSPONDER_OFF_BURN_LEVEL_MOD_ID, 1f);

        stat.apply(lit, members);

        assertEquals(contribution, modifierOn.apply(fleetStat.apply(dark)).getValue(), EPSILON);
        assertNull(modifierOn.apply(fleetStat.apply(lit)));
    }
}
