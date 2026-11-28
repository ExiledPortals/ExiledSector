package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.StardustSwarm;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.Random;

final class StardustArcs {

    static final float THICKNESS = 15f;

    private StardustArcs() {
    }

    static void maybeBetweenMotes(ShipAPI ship, StardustSwarm swarm, float chancePerSecond, float amount, Random random,
                                  Color fringe, Color core) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || amount <= 0f || random.nextFloat() >= chancePerSecond * amount) {
            return;
        }
        Vector2f from = swarm.randomMoteLocation();
        Vector2f to = swarm.randomMoteLocation();
        if (from != null && to != null && (from.x != to.x || from.y != to.y)) {
            engine.spawnEmpArcVisual(from, ship, to, ship, THICKNESS, fringe, core);
        }
    }

    static void fromMotesToShip(ShipAPI ship, StardustSwarm swarm, int arcs, Color fringe, Color core) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }
        for (int arc = 0; arc < arcs; arc++) {
            Vector2f from = swarm.randomMoteLocation();
            if (from == null) {
                return;
            }
            engine.spawnEmpArcVisual(from, ship, new Vector2f(ship.getLocation()), ship, THICKNESS, fringe, core);
        }
    }
}
