package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.DamageTakenReductionListener;

final class AutomatedShieldDamageListener extends DamageTakenReductionListener {

    static final String REDUCTION_PERCENT_KEY = "exiledSector_shieldDamageTakenFromAutomatedPercent";
    private static final String MOD_ID_PREFIX = "exiledSector_automatedShieldDamage_";

    AutomatedShieldDamageListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX, REDUCTION_PERCENT_KEY);
    }

    @Override
    protected boolean isReducedHit(Object param, DamageAPI damage, boolean shieldHit) {
        if (!shieldHit) {
            return false;
        }
        ShipAPI attacker = CombatQueries.attackingShip(null, param);
        return attacker != null && Misc.isAutomated(attacker) && CombatQueries.isHostile(ownerShip, attacker);
    }
}
