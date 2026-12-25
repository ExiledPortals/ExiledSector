package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;

public final class ConcussionShells {

    private ConcussionShells() {
    }

    public static float chancePercent(float chancePercentPerSecondBetweenShots, DerivedWeaponStatsAPI weaponStats, MutableShipStatsAPI shipStats) {
        float shotsPerSecond = ShotRateChance.shotsPerSecond(weaponStats, ShotRateChance.rateOfFireMult(shipStats, WeaponType.BALLISTIC));
        return ShotRateChance.percent(chancePercentPerSecondBetweenShots, shotsPerSecond);
    }
}
