package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;

public final class WeaponCycles {

    private static final float MIN_COOLDOWN_SECONDS = 0.00000001f;

    private WeaponCycles() {
    }

    public static boolean isSustainedBeam(WeaponAPI weapon) {
        return weapon.isBeam() && !weapon.isBurstBeam();
    }

    public static void hastenCooldown(WeaponAPI weapon, float amount, float extraRate) {
        float cooldownRemaining = weapon.getCooldownRemaining();
        if (cooldownRemaining > 0f && !weapon.isInBurst()) {
            weapon.setRemainingCooldownTo(Math.max(MIN_COOLDOWN_SECONDS, cooldownRemaining - amount * extraRate));
        }
    }

    public static void refundSoftFlux(ShipAPI ship, float refund) {
        FluxTrackerAPI flux = ship.getFluxTracker();
        if (refund <= 0f || flux == null) {
            return;
        }
        float softFlux = flux.getCurrFlux() - flux.getHardFlux();
        if (softFlux > 0f) {
            flux.decreaseFlux(Math.min(softFlux, refund));
        }
    }
}
