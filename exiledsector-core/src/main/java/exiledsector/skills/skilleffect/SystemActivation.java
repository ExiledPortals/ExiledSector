package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.CombatGate;

public final class SystemActivation {

    private boolean wasActive;

    public boolean justActivated(ShipAPI ship) {
        boolean active = CombatGate.SYSTEM_ACTIVE.holds(ship);
        boolean activated = active && !wasActive;
        wasActive = active;
        return activated;
    }
}
