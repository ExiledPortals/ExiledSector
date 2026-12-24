package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

final class WingBurnDrive implements AdvanceableListener {

    static final float CHECK_SECONDS = 0.25f;
    static final float ATTACK_START_DISTANCE = 1000f;
    static final float ATTACK_MAX_DISTANCE = 3000f;
    static final float ATTACK_STOP_DISTANCE = 700f;
    static final float RETURN_START_DISTANCE = 1000f;
    static final float RETURN_STOP_DISTANCE = 500f;
    static final float START_ANGLE = 10f;
    static final float STOP_ANGLE = 30f;

    private final ShipAPI strikecraft;
    private final TickTimer checkTimer = new TickTimer(CHECK_SECONDS);

    WingBurnDrive(ShipAPI strikecraft) {
        this.strikecraft = strikecraft;
    }

    static StrikecraftLine line() {
        return (strikecraft, carrier, modId, value) -> {
            if (strikecraft.getWing() != null && !strikecraft.hasListenerOfClass(WingBurnDrive.class)) {
                strikecraft.addListener(new WingBurnDrive(strikecraft));
            }
        };
    }

    @Override
    public void advance(float amount) {
        if (!checkTimer.advance(amount)) {
            return;
        }
        ShipSystemAPI burnDrive = strikecraft.getSystem();
        if (burnDrive == null || !strikecraft.isAlive() || strikecraft.isLanding()) {
            return;
        }
        Destination destination = destination();
        if (burnDrive.isActive()) {
            if (destination == null || destination.reached(strikecraft) || angleTo(destination.location()) > STOP_ANGLE) {
                burnDrive.deactivate();
            }
        } else if (destination != null && destination.worthBurning(strikecraft) && angleTo(destination.location()) <= START_ANGLE
                && burnDrive.canBeActivated()) {
            strikecraft.useSystem();
        }
    }

    private Destination destination() {
        FighterWingAPI wing = strikecraft.getWing();
        if (wing != null && wing.isReturning(strikecraft) && wing.getSourceShip() != null) {
            return new Destination(wing.getSourceShip().getLocation(), RETURN_START_DISTANCE, Float.MAX_VALUE, RETURN_STOP_DISTANCE);
        }
        CombatEntityAPI target = attackTarget();
        return target == null ? null : new Destination(target.getLocation(), ATTACK_START_DISTANCE, ATTACK_MAX_DISTANCE, ATTACK_STOP_DISTANCE);
    }

    private CombatEntityAPI attackTarget() {
        if (strikecraft.getAIFlags() != null && strikecraft.getAIFlags().getCustom(AIFlags.TARGET_FOR_SHIP_SYSTEM) instanceof ShipAPI target
                && target.isAlive() && CombatQueries.isHostile(strikecraft, target)) {
            return target;
        }
        ShipAPI shipTarget = strikecraft.getShipTarget();
        return shipTarget != null && shipTarget.isAlive() && CombatQueries.isHostile(strikecraft, shipTarget) ? shipTarget : null;
    }

    private float angleTo(Vector2f location) {
        float bearing = Misc.getAngleInDegreesStrict(strikecraft.getLocation(), location);
        return Math.abs(Misc.getAngleDiff(strikecraft.getFacing(), bearing));
    }

    record Destination(Vector2f location, float startDistance, float maxDistance, float stopDistance) {

        boolean worthBurning(ShipAPI strikecraft) {
            float distance = Misc.getDistance(strikecraft.getLocation(), location);
            return distance >= startDistance && distance <= maxDistance;
        }

        boolean reached(ShipAPI strikecraft) {
            return Misc.getDistance(strikecraft.getLocation(), location) <= stopDistance;
        }
    }
}
