package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import exiledsector.skills.skilleffect.ShipCombatListener;

abstract class StardustListener extends ShipCombatListener {

    protected final StardustSwarms swarms;
    private StardustSwarm swarm;

    protected StardustListener(ShipAPI ownerShip, String modIdPrefix, StardustSwarms swarms) {
        super(ownerShip, modIdPrefix);
        this.swarms = swarms;
    }

    protected final StardustSwarm swarm() {
        if (swarm == null) {
            swarm = swarms.of(ownerShip);
        }
        return swarm;
    }

    protected final StardustSwarm createdSwarm() {
        if (swarm == null) {
            swarm = swarms.createFor(ownerShip);
        }
        return swarm;
    }
}
