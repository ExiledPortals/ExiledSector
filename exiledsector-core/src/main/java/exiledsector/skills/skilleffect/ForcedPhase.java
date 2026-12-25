package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import exiledsector.combat.CombatQueries;

public final class ForcedPhase {

    static final float PHASED_ALPHA = 0.25f;
    static final String UPKEEP_MOD_ID = "exiledSector_forcedPhase";

    private ForcedPhase() {
    }

    public static void hold(ShipAPI ship) {
        holdOne(ship);
        for (ShipAPI module : ship.getChildModulesCopy()) {
            if (CombatQueries.isAliveNotHulk(module)) {
                holdOne(module);
            }
        }
    }

    public static void release(ShipAPI ship) {
        releaseOne(ship);
        for (ShipAPI module : ship.getChildModulesCopy()) {
            releaseOne(module);
        }
    }

    private static void holdOne(ShipAPI ship) {
        ShipSystemAPI cloak = phaseCloakToForce(ship);
        if (cloak != null) {
            ship.getMutableStats().getPhaseCloakUpkeepCostBonus().modifyMult(UPKEEP_MOD_ID, 0f);
            cloak.forceState(ShipSystemAPI.SystemState.ACTIVE, 1f);
        } else {
            ship.setPhased(true);
            ship.setExtraAlphaMult(PHASED_ALPHA);
            ship.setApplyExtraAlphaToEngines(true);
        }
        ship.setHoldFireOneFrame(true);
        ship.blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
        ship.blockCommandForOneFrame(ShipCommand.USE_SYSTEM);
        ship.blockCommandForOneFrame(ShipCommand.VENT_FLUX);
        ShieldAPI shield = ship.getShield();
        if (shield != null && shield.isOn()) {
            shield.toggleOff();
        }
    }

    private static void releaseOne(ShipAPI ship) {
        ShipSystemAPI cloak = phaseCloakToForce(ship);
        if (cloak != null) {
            ship.getMutableStats().getPhaseCloakUpkeepCostBonus().unmodify(UPKEEP_MOD_ID);
            cloak.forceState(ShipSystemAPI.SystemState.IDLE, 0f);
        }
        ship.setPhased(false);
        ship.setExtraAlphaMult(1f);
    }

    static ShipSystemAPI phaseCloakToForce(ShipAPI ship) {
        ShipSystemAPI cloak = PhaseCloak.of(ship);
        return cloak != null && cloak.getSpecAPI() != null && cloak.getSpecAPI().isPhaseCloak() ? cloak : null;
    }
}
