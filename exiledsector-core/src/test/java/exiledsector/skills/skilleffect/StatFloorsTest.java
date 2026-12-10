package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatFloorsTest {

    private static final float EPSILON = 1e-4f;
    private static final float BASE_PHASE_COST = 100f;

    private final MutableShipStatsAPI stats = TestStats.create();

    private StatBonus deploymentPoints() {
        return stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD);
    }

    private float deploymentPointsCost() {
        return Math.round(deploymentPoints().computeEffective(stats.getSuppliesToRecover().getBaseValue()));
    }

    @Test
    void phaseCostReductionsPastAllOfItStopAtZero() {
        stats.getPhaseCloakActivationCostBonus().modifyPercent("tree", -150f);
        stats.getPhaseCloakUpkeepCostBonus().modifyPercent("tree", -120f);

        StatFloors.apply(stats);

        assertEquals(0f, stats.getPhaseCloakActivationCostBonus().computeEffective(BASE_PHASE_COST), EPSILON);
        assertEquals(0f, stats.getPhaseCloakUpkeepCostBonus().computeEffective(BASE_PHASE_COST), EPSILON);
    }

    @Test
    void reductionsThatLeaveSomeCostAreUntouched() {
        stats.getPhaseCloakActivationCostBonus().modifyPercent("tree", -60f);
        stats.getCrewLossMult().modifyPercent("tree", -75f);
        stats.getSuppliesToRecover().setBaseValue(20f);
        deploymentPoints().modifyPercent("tree", -50f);

        StatFloors.apply(stats);

        assertEquals(40f, stats.getPhaseCloakActivationCostBonus().computeEffective(BASE_PHASE_COST), EPSILON);
        assertEquals(0.25f, stats.getCrewLossMult().getModifiedValue(), EPSILON);
        assertEquals(10f, deploymentPointsCost(), EPSILON);
    }

    @Test
    void theFloorFollowsTheReductionWhenStatsAreAppliedAgain() {
        StatBonus activationCost = stats.getPhaseCloakActivationCostBonus();
        activationCost.modifyPercent("tree", -150f);
        StatFloors.apply(stats);

        activationCost.modifyPercent("tree", -80f);
        StatFloors.apply(stats);

        assertEquals(20f, activationCost.computeEffective(BASE_PHASE_COST), EPSILON);
    }

    @Test
    void crewLossReductionsPastAllOfThemStopAtNoLosses() {
        stats.getCrewLossMult().modifyPercent("tree", -175f);
        stats.getCrewLossMult().modifyMult("blast_doors", 0.4f);

        StatFloors.apply(stats);

        assertEquals(0f, stats.getCrewLossMult().getModifiedValue(), EPSILON);
    }

    @Test
    void deploymentPointsNeverDropBelowOne() {
        stats.getSuppliesToRecover().setBaseValue(40f);
        deploymentPoints().modifyPercent("tree", -105f);
        deploymentPoints().modifyMult("chart", 0.5f);

        StatFloors.apply(stats);

        assertEquals(1f, deploymentPointsCost(), EPSILON);
    }

    @Test
    void damageTakenReductionsStopAtEightyPercentOnEveryDamageTakenStat() {
        stats.getHullDamageTakenMult().modifyPercent("tree", -70f);
        stats.getHullDamageTakenMult().modifyPercent("aura", -40f);
        stats.getEnergyShieldDamageTakenMult().modifyPercent("tree", -95f);
        stats.getArmorDamageTakenMult().modifyPercent("tree", -50f);

        StatFloors.apply(stats);

        assertEquals(0.2f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(0.2f, stats.getEnergyShieldDamageTakenMult().getModifiedValue(), EPSILON);
        assertEquals(0.5f, stats.getArmorDamageTakenMult().getModifiedValue(), EPSILON);
    }

    @Test
    void theDamageTakenFloorFollowsAReductionRemovedMidCombat() {
        stats.getHullDamageTakenMult().modifyPercent("tree", -60f);
        stats.getHullDamageTakenMult().modifyPercent("listener", -40f);
        StatFloors.floorDamageTaken(stats);
        assertEquals(0.2f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);

        stats.getHullDamageTakenMult().unmodify("listener");
        StatFloors.floorDamageTaken(stats);

        assertEquals(0.4f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);
    }

    @Test
    void theDamageTakenFloorLeavesDeliberateInvulnerabilityAlone() {
        stats.getHullDamageTakenMult().modifyPercent("tree", -30f);
        stats.getHullDamageTakenMult().modifyMult("afterimage", 0f);

        StatFloors.apply(stats);

        assertEquals(0f, stats.getHullDamageTakenMult().getModifiedValue(), EPSILON);
    }

    @Test
    void systemCooldownReductionsStopAtSeventyFivePercent() {
        stats.getSystemCooldownBonus().modifyPercent("tree", -60f);
        stats.getSystemCooldownBonus().modifyPercent("scar", -30f);

        StatFloors.apply(stats);

        assertEquals(2.5f, stats.getSystemCooldownBonus().computeEffective(10f), EPSILON);

        stats.getSystemCooldownBonus().unmodify("scar");
        StatFloors.apply(stats);

        assertEquals(4f, stats.getSystemCooldownBonus().computeEffective(10f), EPSILON);
    }

    @Test
    void shipsThatCostNothingAndDeliberatelyFreeCopiesAreLeftAlone() {
        deploymentPoints().modifyPercent("tree", -50f);
        StatFloors.apply(stats);
        assertEquals(0f, deploymentPointsCost(), EPSILON);

        stats.getSuppliesToRecover().setBaseValue(40f);
        deploymentPoints().modifyMult("afterimage", 0f);
        StatFloors.apply(stats);
        assertEquals(0f, deploymentPointsCost(), EPSILON);
    }
}
