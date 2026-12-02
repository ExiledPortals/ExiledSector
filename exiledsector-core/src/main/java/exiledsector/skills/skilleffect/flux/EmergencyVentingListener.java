package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class EmergencyVentingListener extends ShipCombatListener implements AdvanceableListener {

    static final String OVERLOAD_SECONDS_KEY = "exiledSector_emergencyVentingOverloadSeconds";
    private static final String MOD_ID_PREFIX = "exiledSector_emergencyVenting_";

    private boolean ventPending;

    EmergencyVentingListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    boolean ventPending() {
        return ventPending;
    }

    @Override
    public void advance(float amount) {
        if (!ownerShip.isAlive()) {
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        float maxSeconds = magnitude(OVERLOAD_SECONDS_KEY);
        if (!ventPending && maxSeconds > 0f && flux.getOverloadTimeRemaining() >= maxSeconds
                && ownerShip.getMutableStats().getVentRateMult().getModifiedValue() > 0f) {
            flux.stopOverload();
            flux.beginOverloadWithTotalBaseDuration(maxSeconds);
            ventPending = true;
        }
        if (ventPending && !flux.isOverloadedOrVenting()) {
            ownerShip.giveCommand(ShipCommand.VENT_FLUX, true, 1);
            ventPending = false;
        }
    }
}
