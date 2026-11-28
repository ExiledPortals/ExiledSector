package exiledsector.compat;

import com.fs.starfarer.api.combat.ShipAPI;
import org.lwjgl.util.vector.Vector2f;

public interface StardustSwarm {

    int activeMotes();

    int maintainedMotes();

    int moteCeiling();

    void maintain(int motes, float regenerationPerSecond);

    void spawnMotes(int count, Vector2f center, float radius);

    default void spawnMotesAround(ShipAPI ship, float motes) {
        int count = Math.round(motes);
        if (count > 0) {
            spawnMotes(count, ship.getLocation(), ship.getCollisionRadius());
        }
    }

    void takeAllMotesFrom(StardustSwarm other);

    Vector2f randomMoteLocation();
}
