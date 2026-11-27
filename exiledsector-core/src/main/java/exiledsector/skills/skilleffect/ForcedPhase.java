package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipSystemAPI;

public final class ForcedPhase {

    static final float PHASED_ALPHA = 0.25f;

    private ForcedPhase() {
    }

    public static void hold(ShipAPI ship) {
        ship.setPhased(true);
        ship.setExtraAlphaMult(PHASED_ALPHA);
        ship.setApplyExtraAlphaToEngines(true);
        ship.setHoldFireOneFrame(true);
        ship.blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
        ship.blockCommandForOneFrame(ShipCommand.USE_SYSTEM);
        ship.blockCommandForOneFrame(ShipCommand.VENT_FLUX);
        ShieldAPI shield = ship.getShield();
        if (shield != null && shield.isOn()) {
            shield.toggleOff();
        }
    }

    public static void release(ShipAPI ship) {
        if (phaseCloakActive(ship)) {
            return;
        }
        ship.setPhased(false);
        ship.setExtraAlphaMult(1f);
    }

    public static boolean phaseCloakActive(ShipAPI ship) {
        ShipSystemAPI cloak = ship.getPhaseCloak();
        ShipSystemAPI system = ship.getSystem();
        return (cloak != null && cloak.isActive())
                || (system != null && system.isActive() && system.getSpecAPI() != null && system.getSpecAPI().isPhaseCloak());
    }
}
