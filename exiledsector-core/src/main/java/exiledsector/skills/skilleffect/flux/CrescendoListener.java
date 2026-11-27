package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;

final class CrescendoListener extends ShipCombatListener implements AdvanceableListener {

    static final String PERCENT_PER_STACK_KEY = "exiledSector_crescendoPercentPerStack";
    static final float SECONDS_PER_STACK = 5f;
    static final int MAX_STACKS = 10;
    private static final String MOD_ID_PREFIX = "exiledSector_crescendo_";
    private static final ScaledBonus CRESCENDO = new ScaledBonus(
            ScaledBonus.percent(WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), PERCENT_PER_STACK_KEY));

    private final ScaledBonus.Tracker crescendoTracker = CRESCENDO.tracker();
    private float steadySeconds;

    CrescendoListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    static int stacks(float steadySeconds) {
        return Math.min(MAX_STACKS, (int) (Math.max(0f, steadySeconds) / SECONDS_PER_STACK));
    }

    int stacks() {
        return (int) crescendoTracker.appliedScale();
    }

    @Override
    public void advance(float amount) {
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (!ownerIsAliveNotHulk() || flux == null || flux.isOverloadedOrVenting()) {
            steadySeconds = 0f;
        } else {
            steadySeconds = Math.min(steadySeconds + amount, MAX_STACKS * SECONDS_PER_STACK);
        }
        crescendoTracker.apply(ownerShip.getMutableStats(), modId, stacks(steadySeconds));
    }
}
