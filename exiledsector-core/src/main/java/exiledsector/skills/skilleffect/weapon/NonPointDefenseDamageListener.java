package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DamagePercentListener;

final class NonPointDefenseDamageListener extends DamagePercentListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_nonPointDefenseWeaponDamagePercent";
    private static final String MOD_ID_PREFIX = "exiledSector_nonPointDefenseDamage_";

    NonPointDefenseDamageListener(ShipAPI ownerShip) {
        super(ownerShip, ownerShip, MOD_ID_PREFIX);
    }

    @Override
    protected float damagePercent(Object param, CombatEntityAPI target) {
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (weapon == null || isPointDefense(weapon)) {
            return 0f;
        }
        return magnitude(DAMAGE_PERCENT_KEY);
    }

    static boolean isPointDefense(WeaponAPI weapon) {
        return weapon.hasAIHint(AIHints.PD) || weapon.hasAIHint(AIHints.PD_ONLY);
    }
}
