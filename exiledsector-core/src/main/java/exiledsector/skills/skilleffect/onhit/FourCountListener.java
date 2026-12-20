package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DamagePercentListener;

import java.util.IdentityHashMap;
import java.util.Map;

final class FourCountListener extends DamagePercentListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_fourCountDamagePercent";
    static final int COUNT = 4;
    private static final String MOD_ID_PREFIX = "exiledSector_fourCount_";

    private final Map<WeaponAPI, Integer> hitsByWeapon = new IdentityHashMap<>();

    FourCountListener(ShipAPI ownerShip) {
        super(ownerShip, ownerShip, MOD_ID_PREFIX);
    }

    static boolean onTheBeat(int hitNumber) {
        return hitNumber > 0 && hitNumber % COUNT == 0;
    }

    boolean countHit(WeaponAPI weapon) {
        int hitNumber = hitsByWeapon.merge(weapon, 1, (counted, one) -> counted % COUNT + one);
        return onTheBeat(hitNumber);
    }

    @Override
    protected float damagePercent(Object param, CombatEntityAPI target) {
        if (!(param instanceof DamagingProjectileAPI projectile) || CombatQueries.hostileShip(ownerShip, target) == null) {
            return 0f;
        }
        WeaponAPI weapon = projectile.getWeapon();
        float percent = magnitude(DAMAGE_PERCENT_KEY, weapon);
        if (weapon == null || percent <= 0f || !countHit(weapon)) {
            return 0f;
        }
        return percent;
    }
}
