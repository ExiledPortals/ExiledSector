package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.StardustSwarm;
import exiledsector.compat.StardustSwarms;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.Map;

final class FakeStardust implements StardustSwarms {

    private final Map<ShipAPI, Swarm> swarmsByShip = new HashMap<>();

    Swarm give(ShipAPI ship, int activeMotes) {
        Swarm swarm = new Swarm();
        swarm.activeMotes = activeMotes;
        swarmsByShip.put(ship, swarm);
        return swarm;
    }

    Swarm swarmOf(ShipAPI ship) {
        return swarmsByShip.get(ship);
    }

    @Override
    public StardustSwarm of(ShipAPI ship) {
        return swarmsByShip.get(ship);
    }

    @Override
    public StardustSwarm createFor(ShipAPI ship) {
        return swarmsByShip.computeIfAbsent(ship, created -> new Swarm());
    }

    static final class Swarm implements StardustSwarm {

        int activeMotes;
        int maintainedMotes;
        int moteCeiling = Integer.MAX_VALUE;
        float regenerationPerSecond;
        int spawnedMotes;
        Vector2f spawnCenter;
        float spawnRadius;

        @Override
        public int activeMotes() {
            return activeMotes;
        }

        @Override
        public int maintainedMotes() {
            return maintainedMotes;
        }

        @Override
        public int moteCeiling() {
            return moteCeiling;
        }

        @Override
        public void maintain(int motes, float regenerationPerSecond) {
            this.maintainedMotes = motes;
            this.regenerationPerSecond = regenerationPerSecond;
        }

        @Override
        public void spawnMotes(int count, Vector2f center, float radius) {
            spawnedMotes += count;
            activeMotes += count;
            spawnCenter = center;
            spawnRadius = radius;
        }

        @Override
        public void takeAllMotesFrom(StardustSwarm other) {
            if (!(other instanceof Swarm donor) || donor == this) {
                return;
            }
            activeMotes += donor.activeMotes;
            donor.activeMotes = 0;
        }

        @Override
        public Vector2f randomMoteLocation() {
            return null;
        }
    }
}
