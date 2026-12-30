package exiledsector.skills.skilleffect.scar;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.persistence.CombatData;
import exiledsector.skills.skilleffect.CombatQueries;

public final class AllyProximity {

    public static final float ALLY_RANGE = 1000f;
    static final float RECHECK_SECONDS = 0.5f;
    private static final String READING_KEY = "exiledSector_scarAllyProximity";

    private AllyProximity() {
    }

    public static boolean hasAllyNearby(ShipAPI ship) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return false;
        }
        float now = engine.getTotalElapsedTime(false);
        Reading reading = CombatData.getOrCreate(ship, READING_KEY, Reading.class, Reading::new);
        if (now >= reading.nextCheckTime) {
            reading.allyNearby = scan(engine, ship);
            reading.nextCheckTime = now + RECHECK_SECONDS;
        }
        return reading.allyNearby;
    }

    static boolean scan(CombatEngineAPI engine, ShipAPI ship) {
        return CombatQueries.anyShipNear(engine.getShipGrid(), ship.getLocation(), ALLY_RANGE, other -> isNearbyAlly(ship, other));
    }

    /*
     * @sps ally-proximity.nearby-ally
     * @what Test a combat grid candidate for the nearby ally bonus.
     * @params ship - Ship at the center of the proximity check.
     * @params other - Candidate ship returned by the grid.
     * @pre Both ships are available for combat queries.
     * @returns True for a distinct live ally within 1,000 units center to center, excluding fighters, drones, afterimages and parts of the same station.
     * @sideEffects none
     */
    static boolean isNearbyAlly(ShipAPI ship, ShipAPI other) {
        return CombatQueries.isAlliedShip(ship, other) && !CombatQueries.isSameStation(ship, other)
                && CombatQueries.withinRadius(other.getLocation(), ship.getLocation(), ALLY_RANGE);
    }

    private static final class Reading {
        private float nextCheckTime = -1f;
        private boolean allyNearby;
    }
}
