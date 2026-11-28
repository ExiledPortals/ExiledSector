package exiledsector.compat;

import org.lwjgl.util.vector.Vector2f;

public interface StardustSwarm {

    int activeMotes();

    int maintainedMotes();

    void maintain(int motes, float regenerationPerSecond);

    void spawnMotes(int count, Vector2f center, float radius);

    void takeAllMotesFrom(StardustSwarm other);

    Vector2f randomMoteLocation();
}
