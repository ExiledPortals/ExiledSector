package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.SkillEffectSupport;

final class IntrusionTurnToward implements AdvanceableListener {

    private final ShipAPI turningShip;
    private ShipAPI lure;
    private final Countdown turnTime = new Countdown();

    IntrusionTurnToward(ShipAPI turningShip) {
        this.turningShip = turningShip;
    }

    static void start(ShipAPI target, ShipAPI lure, float seconds) {
        IntrusionTurnToward turn = SkillEffectSupport.ensureListener(target, IntrusionTurnToward.class, IntrusionTurnToward::new);
        turn.lure = lure;
        if (seconds > turn.turnTime.secondsLeft()) {
            turn.turnTime.start(seconds);
        }
    }

    float remainingSeconds() {
        return turnTime.secondsLeft();
    }

    @Override
    public void advance(float amount) {
        turnTime.advance(amount);
        if (!turnTime.isRunning() || lure == null || !CombatQueries.isAliveNotHulk(turningShip) || !CombatQueries.isAliveNotHulk(lure)) {
            turnTime.stop();
            lure = null;
            turningShip.removeListener(this);
            return;
        }
        float angleToLure = RamPilotListener.angleToAim(turningShip.getLocation(), turningShip.getFacing(), lure.getLocation());
        ShipCommand turn = RamPilotListener.turnCommand(angleToLure, turningShip.getAngularVelocity(), turningShip.getTurnAcceleration());
        turningShip.blockCommandForOneFrame(ShipCommand.TURN_LEFT == turn ? ShipCommand.TURN_RIGHT : ShipCommand.TURN_LEFT);
        if (turn == null) {
            turningShip.blockCommandForOneFrame(ShipCommand.TURN_RIGHT);
            return;
        }
        turningShip.giveCommand(turn, null, 0);
    }
}
