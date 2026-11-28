package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.Flagships;
import exiledsector.skills.skilleffect.ForcedPhase;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

final class KindredShuntListener extends ShipCombatListener implements AdvanceableListener {

    static final String HULL_THRESHOLD_PERCENT_KEY = "exiledSector_kindredShuntHullThresholdPercent";
    static final float COOLDOWN_SECONDS = 45f;
    static final float HARD_FLUX_PERCENT = 30f;
    static final float SHUNT_SPEED = 1800f;
    static final float ARRIVAL_GAP = 150f;
    static final float MIN_TRIGGER_GAP = 1000f;
    static final float MAX_SHUNT_SECONDS = 4f;
    private static final float CHECK_SECONDS = 0.25f;

    private final TickTimer checkTimer = new TickTimer(CHECK_SECONDS);
    private final Countdown cooldown = new Countdown();
    private ShipAPI shuntTarget;
    private float shuntSeconds;

    KindredShuntListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static boolean flagshipNeedsHelp(float flagshipHullLevel, float thresholdPercent) {
        return thresholdPercent > 0f && flagshipHullLevel * 100f < thresholdPercent;
    }

    static Vector2f arrivalPoint(Vector2f flagshipLocation, float flagshipRadius, Vector2f shipLocation, float shipRadius) {
        Vector2f outward = Vector2f.sub(shipLocation, flagshipLocation, null);
        if (outward.lengthSquared() <= 0f) {
            outward.set(1f, 0f);
        }
        outward.normalise(outward);
        outward.scale(flagshipRadius + shipRadius + ARRIVAL_GAP);
        return Vector2f.add(flagshipLocation, outward, null);
    }

    static float hardFluxToBuild(float maxFlux, float currentFlux) {
        return Math.max(0f, Math.min(maxFlux * HARD_FLUX_PERCENT / 100f, maxFlux - currentFlux - 1f));
    }

    @Override
    public void advance(float amount) {
        cooldown.advance(amount);
        if (shuntTarget != null) {
            continueShunt(amount);
            return;
        }
        if (cooldown.isRunning() || !checkTimer.advance(amount) || !canShunt()) {
            return;
        }
        ShipAPI flagship = Flagships.deployedFlagshipOf(ownerShip);
        if (flagship != null && CombatQueries.isAliveNotHulk(flagship)
                && flagshipNeedsHelp(flagship.getHullLevel(), magnitude(HULL_THRESHOLD_PERCENT_KEY)) && farFrom(flagship)) {
            shuntTarget = flagship;
            shuntSeconds = 0f;
            cooldown.start(COOLDOWN_SECONDS);
        }
    }

    private boolean canShunt() {
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        return ownerIsAliveNotHulk() && !ownerShip.isRetreating() && !ownerShip.isPhased()
                && ownerShip.getParentStation() == null && flux != null && !flux.isOverloadedOrVenting();
    }

    private boolean farFrom(ShipAPI flagship) {
        float gap = MIN_TRIGGER_GAP + flagship.getCollisionRadius() + ownerShip.getCollisionRadius();
        return !CombatQueries.withinRadius(ownerShip.getLocation(), flagship.getLocation(), gap);
    }

    private void continueShunt(float amount) {
        shuntSeconds += amount;
        if (!ownerIsAliveNotHulk() || !CombatQueries.isAliveNotHulk(shuntTarget) || shuntSeconds > MAX_SHUNT_SECONDS) {
            finishShunt(false);
            return;
        }
        ForcedPhase.hold(ownerShip);
        Vector2f location = ownerShip.getLocation();
        Vector2f destination = arrivalPoint(shuntTarget.getLocation(), shuntTarget.getCollisionRadius(), location,
                ownerShip.getCollisionRadius());
        Vector2f toDestination = Vector2f.sub(destination, location, null);
        float distance = toDestination.length();
        float step = SHUNT_SPEED * amount;
        ownerShip.getVelocity().set(shuntTarget.getVelocity());
        if (distance <= step) {
            location.set(destination);
            finishShunt(true);
            return;
        }
        toDestination.scale(step / distance);
        Vector2f.add(location, toDestination, location);
    }

    private void finishShunt(boolean arrived) {
        shuntTarget = null;
        ForcedPhase.release(ownerShip);
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (arrived && flux != null && ownerIsAliveNotHulk()) {
            flux.increaseFlux(hardFluxToBuild(flux.getMaxFlux(), flux.getCurrFlux()), true);
        }
    }
}
