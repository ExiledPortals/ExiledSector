package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ShipCombatListener;

final class EmergencyVentingListener extends ShipCombatListener implements AdvanceableListener {

    static final String OVERLOAD_SECONDS_KEY = "exiledSector_emergencyVentingOverloadSeconds";
    private static final String MOD_ID_PREFIX = "exiledSector_emergencyVenting_";

    private boolean ventPending;

    EmergencyVentingListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    @Override
    public void advance(float amount) {
        if (!ownerShip.isAlive()) {
            return;
        }
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        float maxSeconds = magnitude(OVERLOAD_SECONDS_KEY);
        if (!ventPending && maxSeconds > 0f && ownerShip.getMutableStats().getVentRateMult().getModifiedValue() > 0f) {
            cutOverload(flux, maxSeconds);
        }
        if (ventPending && !flux.isOverloadedOrVenting()) {
            ownerShip.giveCommand(ShipCommand.VENT_FLUX, true, 1);
            ventPending = false;
        }
    }

    private void cutOverload(FluxTrackerAPI flux, float maxSeconds) {
        float remainingSeconds = flux.getOverloadTimeRemaining();
        if (remainingSeconds <= 0f) {
            return;
        }
        StatBonus overloadTime = ownerShip.getMutableStats().getOverloadTimeMod();
        float percentScale = 1f + overloadTime.getPercentMod() / 100f;
        float mult = overloadTime.getMult();
        if (percentScale <= 0f || mult <= 0f) {
            return;
        }
        float baseSeconds = Math.max(0f, (maxSeconds / mult - overloadTime.getFlatBonus()) / percentScale);
        if (overloadTime.computeEffective(baseSeconds) >= remainingSeconds) {
            return;
        }
        flux.stopOverload();
        flux.beginOverloadWithTotalBaseDuration(baseSeconds);
        ventPending = true;
    }
}
