package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.Misc;

final class CrewedShipDamageListener extends TargetDamageBonusListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_damageToCrewedShipsPercent";
    private static final String MOD_ID_PREFIX = "exiledSector_crewedShipDamage_";

    CrewedShipDamageListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX, DAMAGE_PERCENT_KEY);
    }

    @Override
    protected boolean qualifies(ShipAPI target) {
        return !Misc.isAutomated(target);
    }
}
