package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.persistence.CombatData;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.Flagships;

final class FlagshipGuard {

    static final float RANGE = 1500f;
    static final float RECHECK_SECONDS = 0.5f;
    private static final String READING_KEY = "exiledSector_flagshipGuard";

    private FlagshipGuard() {
    }

    static boolean isGuarding(ShipAPI ship) {
        if (!CombatQueries.isAliveNotHulk(ship)) {
            return false;
        }
        ShipAPI flagship = deployedFlagshipOf(ship);
        return flagship != null && CombatQueries.isAliveNotHulk(flagship)
                && CombatQueries.withinRadius(ship.getLocation(), flagship.getLocation(), RANGE);
    }

    private static ShipAPI deployedFlagshipOf(ShipAPI ship) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return null;
        }
        float now = engine.getTotalElapsedTime(false);
        Reading reading = CombatData.getOrCreate(ship, READING_KEY, Reading.class, Reading::new);
        if (now >= reading.nextCheckTime) {
            reading.flagship = Flagships.deployedFlagshipOf(ship);
            reading.nextCheckTime = now + RECHECK_SECONDS;
        }
        return reading.flagship;
    }

    private static final class Reading {
        private float nextCheckTime = -1f;
        private ShipAPI flagship;
    }
}
