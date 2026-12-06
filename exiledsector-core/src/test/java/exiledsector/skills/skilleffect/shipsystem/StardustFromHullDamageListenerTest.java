package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StardustFromHullDamageListenerTest {

    private final FakeStardust stardust = new FakeStardust();
    private final Vector2f location = new Vector2f(100f, 200f);
    private final ShipAPI ship = TestShip.ship("gazer").at(location)
            .dynamic(StardustFromHullDamageListener.MOTES_KEY, 2f).build();

    @BeforeEach
    void setUp() {
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getCollisionRadius()).thenReturn(80f);
    }

    private static final float HULL_PER_STEP = 1000f * StardustFromHullDamageListener.HULL_PERCENT_PER_STEP / 100f;

    private static ApplyDamageResultAPI hullHit(float damage) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(damage);
        return result;
    }

    @Test
    void gainsMotesForEveryStepOfMaximumHullLostAndCarriesTheRemainder() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        StardustFromHullDamageListener listener = new StardustFromHullDamageListener(ship, stardust);

        listener.reportDamageApplied(null, ship, hullHit(0.75f * HULL_PER_STEP));
        assertEquals(0, swarm.spawnedMotes);

        listener.reportDamageApplied(null, ship, hullHit(0.375f * HULL_PER_STEP));
        assertEquals(2, swarm.spawnedMotes);
        assertSame(location, swarm.spawnCenter);
        assertEquals(80f, swarm.spawnRadius, 1e-4f);

        listener.reportDamageApplied(null, ship, hullHit(1.875f * HULL_PER_STEP));
        assertEquals(6, swarm.spawnedMotes);
    }

    @Test
    void roundsFractionalMoteGainsToTheNearestWholeMote() {
        TestShip.setDynamic(ship, StardustFromHullDamageListener.MOTES_KEY, 1.5f);
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        StardustFromHullDamageListener listener = new StardustFromHullDamageListener(ship, stardust);

        listener.reportDamageApplied(null, ship, hullHit(HULL_PER_STEP));
        assertEquals(2, swarm.spawnedMotes);

        TestShip.setDynamic(ship, StardustFromHullDamageListener.MOTES_KEY, 0.4f);
        listener.reportDamageApplied(null, ship, hullHit(HULL_PER_STEP));
        assertEquals(2, swarm.spawnedMotes);
    }

    @Test
    void ignoresDamageToOtherShips() {
        FakeStardust.Swarm swarm = stardust.give(ship, 10);
        ShipAPI other = TestShip.ship().build();

        new StardustFromHullDamageListener(ship, stardust).reportDamageApplied(null, other, hullHit(500f));

        assertEquals(0, swarm.spawnedMotes);
    }

    @Test
    void doesNothingWithoutASwarm() {
        new StardustFromHullDamageListener(ship, stardust).reportDamageApplied(null, ship, hullHit(500f));

        assertNull(stardust.swarmOf(ship));
    }
}
