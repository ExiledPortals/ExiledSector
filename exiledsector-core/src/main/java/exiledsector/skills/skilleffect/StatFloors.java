package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;

public final class StatFloors {

    static final String MOD_ID = "exiledSector_statFloor";
    static final float MIN_DEPLOYMENT_POINTS = 1f;
    private static final float FULL_REDUCTION_PERCENT = -100f;

    private StatFloors() {
    }

    public static void apply(MutableShipStatsAPI stats) {
        floorPhaseCosts(stats);
        floorAtZero(stats.getCrewLossMult());
        floorDeploymentPoints(stats);
    }

    public static void floorPhaseCosts(MutableShipStatsAPI stats) {
        floorAtZero(stats.getPhaseCloakActivationCostBonus());
        floorAtZero(stats.getPhaseCloakUpkeepCostBonus());
    }

    private static void floorAtZero(StatBonus bonus) {
        bonus.unmodifyPercent(MOD_ID);
        float percent = bonus.getPercentMod();
        if (percent < FULL_REDUCTION_PERCENT) {
            bonus.modifyPercent(MOD_ID, FULL_REDUCTION_PERCENT - percent);
        }
    }

    private static void floorAtZero(MutableStat stat) {
        stat.unmodifyPercent(MOD_ID);
        float percent = stat.getPercentMod();
        if (percent < FULL_REDUCTION_PERCENT) {
            stat.modifyPercent(MOD_ID, FULL_REDUCTION_PERCENT - percent);
        }
    }

    private static void floorDeploymentPoints(MutableShipStatsAPI stats) {
        StatBonus deploymentPoints = stats.getDynamic().getMod(Stats.DEPLOYMENT_POINTS_MOD);
        deploymentPoints.unmodifyFlat(MOD_ID);
        float baseDeploymentPoints = stats.getSuppliesToRecover().getBaseValue();
        float mult = deploymentPoints.getMult();
        if (baseDeploymentPoints < MIN_DEPLOYMENT_POINTS || mult <= 0f) {
            return;
        }
        float deploymentPointsCost = deploymentPoints.computeEffective(baseDeploymentPoints);
        if (deploymentPointsCost < MIN_DEPLOYMENT_POINTS) {
            deploymentPoints.modifyFlat(MOD_ID, (MIN_DEPLOYMENT_POINTS - deploymentPointsCost) / mult);
        }
    }
}
