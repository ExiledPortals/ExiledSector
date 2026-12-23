package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.json.JSONObject;

final class CombatShips {

    static final String PLAYER = "player";
    static final String ENEMY = "enemy";
    static final String ALLY = "ally";
    static final String FIGHTER = "fighter";
    static final int PLAYER_SIDE = 0;
    static final int ENEMY_SIDE = 1;

    private CombatShips() {
    }

    static ShipAPI find(CombatEngineAPI engine, String selector) {
        if (PLAYER.equalsIgnoreCase(selector)) {
            return engine.getPlayerShip();
        }
        if (FIGHTER.equalsIgnoreCase(selector)) {
            return firstPlayerSideFighter(engine);
        }
        boolean firstEnemy = ENEMY.equalsIgnoreCase(selector);
        boolean firstAlly = ALLY.equalsIgnoreCase(selector);
        for (ShipAPI ship : engine.getShips()) {
            if (!fighting(ship)) {
                continue;
            }
            if (firstEnemy ? ship.getOwner() == ENEMY_SIDE : firstAlly ? isAlly(engine, ship) : matches(ship, selector)) {
                return ship;
            }
        }
        return null;
    }

    static boolean anyEnemyFighting(CombatEngineAPI engine) {
        for (ShipAPI ship : engine.getShips()) {
            if (fighting(ship) && ship.getOwner() == ENEMY_SIDE) {
                return true;
            }
        }
        return false;
    }

    static boolean anyPlayerSideFighting(CombatEngineAPI engine) {
        for (ShipAPI ship : engine.getShips()) {
            if (fighting(ship) && ship.getOwner() == PLAYER_SIDE && !SpawnFleetStep.isSidelined(ship)) {
                return true;
            }
        }
        return false;
    }

    static String describe(ShipAPI ship) {
        return ship.getName() + " (" + ship.getHullSpec().getHullId() + ")";
    }

    static String distinctKey(JSONObject sideShips, ShipAPI ship) {
        String shipKey = describe(ship);
        String candidateKey = shipKey;
        for (int duplicate = 2; sideShips.has(candidateKey); duplicate++) {
            candidateKey = shipKey + " #" + duplicate;
        }
        return candidateKey;
    }

    private static ShipAPI firstPlayerSideFighter(CombatEngineAPI engine) {
        for (ShipAPI ship : engine.getShips()) {
            if (ship.isFighter() && ship.isAlive() && ship.getOwner() == PLAYER_SIDE) {
                return ship;
            }
        }
        return null;
    }

    private static boolean isAlly(CombatEngineAPI engine, ShipAPI ship) {
        return ship.getOwner() == PLAYER_SIDE && ship != engine.getPlayerShip();
    }

    private static boolean fighting(ShipAPI ship) {
        return ship.isAlive() && !ship.isHulk() && !ship.isFighter();
    }

    private static boolean matches(ShipAPI ship, String selector) {
        return selector.equals(ship.getHullSpec().getHullId()) || selector.equals(ship.getHullSpec().getBaseHullId())
                || selector.equalsIgnoreCase(ship.getName())
                || (ship.getVariant() != null && selector.equals(ship.getVariant().getHullVariantId()));
    }
}
