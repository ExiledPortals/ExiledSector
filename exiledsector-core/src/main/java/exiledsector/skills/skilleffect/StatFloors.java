package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;

import java.util.List;
import java.util.function.Function;

public final class StatFloors {

    static final String MOD_ID = "exiledSector_statFloor";
    static final float MIN_DEPLOYMENT_POINTS = 1f;
    public static final float MAX_DAMAGE_TAKEN_REDUCTION_PERCENT = 80f;
    public static final float MAX_SYSTEM_COOLDOWN_REDUCTION_PERCENT = 75f;
    private static final float FULL_REDUCTION_PERCENT = -100f;
    private static final List<Function<MutableShipStatsAPI, MutableStat>> DAMAGE_TAKEN_STATS = List.of(
            MutableShipStatsAPI::getHullDamageTakenMult, MutableShipStatsAPI::getArmorDamageTakenMult,
            MutableShipStatsAPI::getShieldDamageTakenMult, MutableShipStatsAPI::getEmpDamageTakenMult,
            MutableShipStatsAPI::getKineticDamageTakenMult, MutableShipStatsAPI::getKineticShieldDamageTakenMult,
            MutableShipStatsAPI::getHighExplosiveDamageTakenMult, MutableShipStatsAPI::getHighExplosiveShieldDamageTakenMult,
            MutableShipStatsAPI::getEnergyDamageTakenMult, MutableShipStatsAPI::getEnergyShieldDamageTakenMult,
            MutableShipStatsAPI::getFragmentationDamageTakenMult, MutableShipStatsAPI::getFragmentationShieldDamageTakenMult,
            MutableShipStatsAPI::getBeamDamageTakenMult, MutableShipStatsAPI::getBeamShieldDamageTakenMult,
            MutableShipStatsAPI::getMissileDamageTakenMult, MutableShipStatsAPI::getMissileShieldDamageTakenMult);

    private StatFloors() {
    }

    public static void apply(MutableShipStatsAPI stats) {
        floorPhaseCosts(stats);
        floorAtZero(stats.getCrewLossMult());
        floorDeploymentPoints(stats);
        floorDamageTaken(stats);
        floorSystemCooldown(stats);
    }

    public static void floorPhaseCosts(MutableShipStatsAPI stats) {
        floorAtZero(stats.getPhaseCloakActivationCostBonus());
        floorAtZero(stats.getPhaseCloakUpkeepCostBonus());
    }

    public static void floorDamageTaken(MutableShipStatsAPI stats) {
        for (Function<MutableShipStatsAPI, MutableStat> damageTaken : DAMAGE_TAKEN_STATS) {
            floorDamageTaken(damageTaken.apply(stats));
        }
    }

    public static void floorDamageTaken(MutableStat damageTaken) {
        floorPercent(damageTaken, -MAX_DAMAGE_TAKEN_REDUCTION_PERCENT);
    }

    public static void floorSystemCooldown(MutableShipStatsAPI stats) {
        floorPercent(stats.getSystemCooldownBonus(), -MAX_SYSTEM_COOLDOWN_REDUCTION_PERCENT);
    }

    private static void floorAtZero(StatBonus bonus) {
        floorPercent(bonus, FULL_REDUCTION_PERCENT);
    }

    private static void floorAtZero(MutableStat stat) {
        floorPercent(stat, FULL_REDUCTION_PERCENT);
    }

    private static void floorPercent(StatBonus bonus, float floorPercent) {
        if (bonus == null) {
            return;
        }
        bonus.unmodifyPercent(MOD_ID);
        float percent = bonus.getPercentMod();
        if (percent < floorPercent) {
            bonus.modifyPercent(MOD_ID, floorPercent - percent);
        }
    }

    private static void floorPercent(MutableStat stat, float floorPercent) {
        if (stat == null) {
            return;
        }
        stat.unmodifyPercent(MOD_ID);
        float percent = stat.getPercentMod();
        if (percent < floorPercent) {
            stat.modifyPercent(MOD_ID, floorPercent - percent);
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
