package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.fleet.CrewCompositionAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CrewLossHullDamageListenerTest {

    private static final float EPSILON = 1e-4f;
    private static final float MAX_HULL = 1000f;

    private final MutableStat hullDamageTakenMult = new MutableStat(1f);
    private final MutableStat crewLossMult = new MutableStat(1f);
    private ShipAPI ship;

    @BeforeEach
    void setUp() {
        ship = shipWithCrew(400f);
    }

    private ShipAPI shipWithCrew(float crew) {
        ShipAPI deployed = TestShip.withDynamic(CrewLossHullDamageListener.PERCENT_PER_STEP_KEY, 1f);
        MutableShipStatsAPI stats = deployed.getMutableStats();
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        CrewCompositionAPI composition = mock(CrewCompositionAPI.class);
        when(stats.getHullDamageTakenMult()).thenReturn(hullDamageTakenMult);
        when(stats.getCrewLossMult()).thenReturn(crewLossMult);
        when(deployed.getMaxHitpoints()).thenReturn(MAX_HULL);
        when(deployed.getFleetMember()).thenReturn(member);
        when(member.getCrewComposition()).thenReturn(composition);
        when(composition.getCrew()).thenReturn(crew);
        return deployed;
    }

    private static ApplyDamageResultAPI hullHit(float damage) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(damage);
        return result;
    }

    private static float expectedHullDamageTakenMult(float crew, float hullDamageTaken) {
        float crewLost = CrewLossHullDamageListener.crewLost(crew, hullDamageTaken / MAX_HULL, 1f);
        return 1f - CrewLossHullDamageListener.reductionPercent(1f, crewLost, CrewLossHullDamageListener.MAX_REDUCTION_PERCENT) / 100f;
    }

    @Test
    void crewLostFollowsVanillasPostBattleFormulaAtItsAverageRoll() {
        assertEquals(400f * 0.25f * CrewLossHullDamageListener.AVERAGE_LOSS_ROLL, CrewLossHullDamageListener.crewLost(400f, 0.5f, 1f), EPSILON);
        assertEquals(200f * 0.25f * CrewLossHullDamageListener.AVERAGE_LOSS_ROLL, CrewLossHullDamageListener.crewLost(400f, 0.5f, 0.5f), EPSILON);
        assertEquals(400f, CrewLossHullDamageListener.crewLost(400f, 2f, 1f), EPSILON);
    }

    @Test
    void theReductionGrowsForEveryWholeStepOfCrewLostUpToTheCap() {
        float cap = CrewLossHullDamageListener.MAX_REDUCTION_PERCENT;
        float step = CrewLossHullDamageListener.CREW_PER_STEP;
        assertEquals(0f, CrewLossHullDamageListener.reductionPercent(1f, step * 0.99f, cap), EPSILON);
        assertEquals(3f, CrewLossHullDamageListener.reductionPercent(1f, step * 3.5f, cap), EPSILON);
        assertEquals(cap, CrewLossHullDamageListener.reductionPercent(1f, step * (cap + 5f), cap), EPSILON);
        assertEquals(0f, CrewLossHullDamageListener.reductionPercent(0f, step * (cap + 5f), cap), EPSILON);
    }

    @Test
    void aRaisedCapLetsTheReductionGrowFurther() {
        TestShip.setDynamic(ship, CrewLossHullDamageListener.MAX_REDUCTION_FLAT_KEY, 10f);
        when(ship.getFleetMember().getCrewComposition().getCrew()).thenReturn(10000f);
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(ship);

        listener.reportDamageApplied(null, ship, hullHit(MAX_HULL));

        assertEquals(1f - (CrewLossHullDamageListener.MAX_REDUCTION_PERCENT + 10f) / 100f, hullDamageTakenMult.getModifiedValue(), EPSILON);
    }

    @Test
    void theReductionIsOneLessMultiplierThatCompoundsWithOtherHullDamageTaken() {
        TestShip.setDynamic(ship, CrewLossHullDamageListener.MAX_REDUCTION_FLAT_KEY, -5f);
        when(ship.getFleetMember().getCrewComposition().getCrew()).thenReturn(10000f);
        hullDamageTakenMult.modifyMult("other", 0.85f);
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(ship);

        listener.reportDamageApplied(null, ship, hullHit(MAX_HULL));

        assertEquals(0.7225f, hullDamageTakenMult.getModifiedValue(), EPSILON);
        assertTrue(hullDamageTakenMult.getPercentMods().isEmpty());
    }

    @Test
    void hullHitsThisDeploymentAddUpAndReduceLaterHullDamage() {
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(ship);

        listener.reportDamageApplied(null, ship, hullHit(100f));
        assertEquals(expectedHullDamageTakenMult(400f, 100f), hullDamageTakenMult.getModifiedValue(), EPSILON);

        listener.reportDamageApplied(null, ship, hullHit(300f));

        assertEquals(expectedHullDamageTakenMult(400f, 400f), hullDamageTakenMult.getModifiedValue(), EPSILON);
        assertTrue(hullDamageTakenMult.getModifiedValue() < expectedHullDamageTakenMult(400f, 300f));
    }

    @Test
    void damageToAnotherShipOrToArmorAloneChangesNothing() {
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(ship);

        listener.reportDamageApplied(null, mock(ShipAPI.class), hullHit(900f));
        listener.reportDamageApplied(null, ship, hullHit(0f));

        assertEquals(1f, hullDamageTakenMult.getModifiedValue(), EPSILON);
    }

    @Test
    void aStationModuleCountsItsParentsCrew() {
        ShipAPI module = shipWithCrew(0f);
        ShipAPI parent = shipWithCrew(400f);
        when(module.getParentStation()).thenReturn(parent);
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(module);

        listener.reportDamageApplied(null, module, hullHit(400f));

        assertEquals(expectedHullDamageTakenMult(400f, 400f), hullDamageTakenMult.getModifiedValue(), EPSILON);
        assertTrue(hullDamageTakenMult.getModifiedValue() < 1f);
    }

    @Test
    void crewIsCountedAtTheFirstHullHitNotAtDeployment() {
        ShipAPI module = shipWithCrew(0f);
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(module);
        when(module.getParentStation()).thenReturn(ship);

        listener.reportDamageApplied(null, module, hullHit(400f));

        assertEquals(expectedHullDamageTakenMult(400f, 400f), hullDamageTakenMult.getModifiedValue(), EPSILON);
        assertTrue(hullDamageTakenMult.getModifiedValue() < 1f);
    }

    @Test
    void aShipWithoutCrewGainsNothing() {
        ShipAPI uncrewed = shipWithCrew(0f);
        CrewLossHullDamageListener listener = new CrewLossHullDamageListener(uncrewed);

        listener.reportDamageApplied(null, uncrewed, hullHit(900f));

        assertEquals(1f, hullDamageTakenMult.getModifiedValue(), EPSILON);
    }
}
