package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;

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
        if (shipStats == null || weaponType == null) {
            return 1f;
        }
        return switch (weaponType) {
            case BALLISTIC -> shipStats.getBallisticRoFMult().getModifiedValue();
            case ENERGY -> shipStats.getEnergyRoFMult().getModifiedValue();
            case MISSILE -> shipStats.getMissileRoFMult().getModifiedValue();
            default -> 1f;
        };
    }
}
