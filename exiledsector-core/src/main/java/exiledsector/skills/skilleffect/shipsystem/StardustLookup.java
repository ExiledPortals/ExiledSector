package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;

final class StardustLookup {

    static final float RETRY_SECONDS = 1f;

    private final ShipAPI ship;
    private final StardustSwarms swarms;
    private StardustSwarm swarm;
    private float retryAt = Float.NEGATIVE_INFINITY;

    StardustLookup(ShipAPI ship, StardustSwarms swarms) {
        this.ship = ship;
        this.swarms = swarms;
    }

    StardustSwarm swarm() {
        if (swarm == null) {
            float now = combatSeconds();
            if (now >= retryAt) {
                swarm = swarms.of(ship);
                retryAt = now + RETRY_SECONDS;
            }
        }
        return swarm;
    }

    StardustSwarm createdSwarm() {
        if (swarm == null) {
            swarm = swarms.createFor(ship);
        }
        return swarm;
    }

    StardustSwarm swarmOf(ShipAPI otherShip) {
        return swarms.of(otherShip);
    }

    private static float combatSeconds() {
        CombatEngineAPI engine = Global.getCombatEngine();
        return engine == null ? Float.NEGATIVE_INFINITY : engine.getTotalElapsedTime(false);
    }
}
