package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import exiledsector.skills.skilleffect.ShipDestructionWatch.DestroyedShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

class StardustFromNearbyDestructionListenerTest {

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private final FakeStardust stardust = new FakeStardust();
    private final ShipAPI ship = CombatTestShips.ship().id("gazer").alive().owner(0).at(new Vector2f())
            .dynamic(StardustFromNearbyDestructionListener.MOTES_KEY, 2f).build();

    private static DestroyedShip wreck(Vector2f location, int ownerWhileAlive) {
        ShipAPI wreck = CombatTestShips.ship().owner(ownerWhileAlive).at(location).build();
        when(wreck.getCollisionRadius()).thenReturn(120f);
        return new DestroyedShip(wreck, ownerWhileAlive);
    }

    @Test
    void gainsMotesAtEachEnemyWreckInRange() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        Vector2f location = new Vector2f(600f, 0f);

        new StardustFromNearbyDestructionListener(ship, stardust).onShipsDestroyed(List.of(wreck(location, 1), wreck(new Vector2f(0f, 700f), 1)));

        assertEquals(4, swarm.spawnedMotes);
        assertEquals(120f, swarm.spawnRadius, 1e-4f);
    }

    @Test
    void spawnsTheMotesAtTheWreck() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        Vector2f location = new Vector2f(600f, 0f);

        new StardustFromNearbyDestructionListener(ship, stardust).onShipsDestroyed(List.of(wreck(location, 1)));

        assertSame(location, swarm.spawnCenter);
    }

    @Test
    void ignoresAlliedAndDistantWrecks() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);

        new StardustFromNearbyDestructionListener(ship, stardust)
                .onShipsDestroyed(List.of(wreck(new Vector2f(300f, 0f), 0), wreck(new Vector2f(StardustFromNearbyDestructionListener.RANGE + 500f, 0f), 1)));

        assertEquals(0, swarm.spawnedMotes);
    }
}
