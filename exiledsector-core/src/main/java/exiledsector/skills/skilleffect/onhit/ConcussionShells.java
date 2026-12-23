package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;

public final class ConcussionShells {

    private ConcussionShells() {
    }

    public static float chancePercent(float chancePercentPerSecondBetweenShots, DerivedWeaponStatsAPI weaponStats, MutableShipStatsAPI shipStats) {
        if (weaponStats == null) {
            return 0f;
        }
        float rateOfFireMult = shipStats == null ? 1f : shipStats.getBallisticRoFMult().getModifiedValue();
        float shotsPerSecond = weaponStats.getRoF() * rateOfFireMult;
        return shotsPerSecond > 0f ? chancePercentPerSecondBetweenShots / shotsPerSecond : 0f;
    }
}
