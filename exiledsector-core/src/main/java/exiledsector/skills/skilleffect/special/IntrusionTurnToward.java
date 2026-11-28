package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;

final class IntrusionTurnToward implements AdvanceableListener {

    private final ShipAPI turningShip;
    private ShipAPI lure;
    private float remainingSeconds;

    IntrusionTurnToward(ShipAPI turningShip) {
        this.turningShip = turningShip;
    }

    static void start(ShipAPI target, ShipAPI lure, float seconds) {
        IntrusionTurnToward turn = SkillEffectSupport.ensureListener(target, IntrusionTurnToward.class, IntrusionTurnToward::new);
        turn.lure = lure;
        turn.remainingSeconds = Math.max(turn.remainingSeconds, seconds);
    }

    float remainingSeconds() {
        return remainingSeconds;
    }

    @Override
    public void advance(float amount) {
        remainingSeconds -= amount;
        if (remainingSeconds <= 0f || lure == null || !CombatQueries.isAliveNotHulk(turningShip) || !CombatQueries.isAliveNotHulk(lure)) {
            remainingSeconds = 0f;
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
