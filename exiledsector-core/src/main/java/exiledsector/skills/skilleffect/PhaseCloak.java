package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipSystemAPI;

public final class PhaseCloak {

    private PhaseCloak() {
    }

    public static ShipSystemAPI of(ShipAPI ship) {
        ShipSystemAPI defenseCloak = ship.getPhaseCloak();
        if (defenseCloak != null) {
            return defenseCloak;
        }
        ShipSystemAPI shipSystem = ship.getSystem();
        return shipSystem != null && shipSystem.getSpecAPI() != null && shipSystem.getSpecAPI().isPhaseCloak() ? shipSystem : null;
    }

    public static ShipCommand toggleCommand(ShipAPI ship, ShipSystemAPI phaseCloak) {
        return phaseCloak == ship.getSystem() ? ShipCommand.USE_SYSTEM : ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK;
    }
}
