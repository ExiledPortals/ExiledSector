package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.combat.LiveCombat;

public final class FirstCombatFrame implements AdvanceableListener {

    private final ShipAPI waitingShip;
    private final Runnable joinCombat;

    private FirstCombatFrame(ShipAPI waitingShip, Runnable joinCombat) {
        this.waitingShip = waitingShip;
        this.joinCombat = joinCombat;
    }

    public static void join(ShipAPI ship, Runnable joinCombat) {
        if (LiveCombat.engineOrNull() != null) {
            joinCombat.run();
        } else if (ship != null) {
            ship.addListener(new FirstCombatFrame(ship, joinCombat));
        }
    }

    @Override
    public void advance(float amount) {
        if (LiveCombat.engineOrNull() == null) {
            return;
        }
        waitingShip.removeListener(this);
        joinCombat.run();
    }
}
