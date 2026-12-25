package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.skilleffect.WeaponTypeStats;

public final class ShotRateChance {

    public static final float BEAM_HITS_PER_SECOND = 10f;

    private ShotRateChance() {
    }

    public static float percent(float percentPerSecondBetweenShots, boolean beam, DerivedWeaponStatsAPI weaponStats, WeaponType weaponType,
                                MutableShipStatsAPI shipStats) {
        float shotsPerSecond = beam ? BEAM_HITS_PER_SECOND : shotsPerSecond(weaponStats, rateOfFireMult(shipStats, weaponType));
        return percent(percentPerSecondBetweenShots, shotsPerSecond);
    }

    static float percent(float percentPerSecondBetweenShots, float shotsPerSecond) {
        return shotsPerSecond > 0f ? Math.min(100f, percentPerSecondBetweenShots / shotsPerSecond) : 0f;
    }

    static float shotsPerSecond(DerivedWeaponStatsAPI weaponStats, float rateOfFireMult) {
        return weaponStats == null ? 0f : weaponStats.getRoF() * rateOfFireMult;
    }

    static float rateOfFireMult(MutableShipStatsAPI shipStats, WeaponType weaponType) {
        if (shipStats == null) {
            return 1f;
        }
        MutableStat rateOfFire = WeaponTypeStats.rateOfFire(shipStats, weaponType);
        return rateOfFire == null ? 1f : rateOfFire.getModifiedValue();
    }
}
