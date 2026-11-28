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
        float deltaX = shipLocation.x - flagshipLocation.x;
        float deltaY = shipLocation.y - flagshipLocation.y;
        float length = (float) Math.sqrt(deltaX * deltaX + deltaY * deltaY);
        float standOff = flagshipRadius + shipRadius + ARRIVAL_GAP;
        if (length <= 0f) {
            return new Vector2f(flagshipLocation.x + standOff, flagshipLocation.y);
        }
        return new Vector2f(flagshipLocation.x + deltaX / length * standOff, flagshipLocation.y + deltaY / length * standOff);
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
        return ownerIsAliveNotHulk() && !ownerShip.isCapital() && !ownerShip.isRetreating() && !ownerShip.isPhased()
                && ownerShip.getParentStation() == null && flux != null && !flux.isOverloadedOrVenting();
    }

    private boolean farFrom(ShipAPI flagship) {
        float gap = MIN_TRIGGER_GAP + flagship.getCollisionRadius() + ownerShip.getCollisionRadius();
        return !CombatQueries.withinRadius(ownerShip.getLocation(), flagship.getLocation(), gap);
    }

    private void continueShunt(float amount) {
        shuntSeconds += amount;
        if (!ownerIsAliveNotHulk() || !CombatQueries.isAliveNotHulk(shuntTarget) || shuntSeconds > MAX_SHUNT_SECONDS) {
            finishShunt();
            return;
        }
        ForcedPhase.hold(ownerShip);
        Vector2f location = ownerShip.getLocation();
        Vector2f destination = arrivalPoint(shuntTarget.getLocation(), shuntTarget.getCollisionRadius(), location,
                ownerShip.getCollisionRadius());
        float deltaX = destination.x - location.x;
        float deltaY = destination.y - location.y;
        float distance = (float) Math.sqrt(deltaX * deltaX + deltaY * deltaY);
        float step = SHUNT_SPEED * amount;
        ownerShip.getVelocity().set(shuntTarget.getVelocity());
        if (distance <= step) {
            location.set(destination);
            finishShunt();
            return;
        }
        location.set(location.x + deltaX / distance * step, location.y + deltaY / distance * step);
    }

    private void finishShunt() {
        shuntTarget = null;
        ForcedPhase.release(ownerShip);
        FluxTrackerAPI flux = ownerShip.getFluxTracker();
        if (flux != null && ownerIsAliveNotHulk()) {
            flux.increaseFlux(hardFluxToBuild(flux.getMaxFlux(), flux.getCurrFlux()), true);
        }
    }
}
