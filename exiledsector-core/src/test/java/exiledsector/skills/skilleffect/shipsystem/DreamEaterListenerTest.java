package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class DreamEaterListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private final FakeStardust stardust = new FakeStardust();
    private final ShipAPI ship = TestShip.ship("gazer")
            .dynamic(DreamEaterListener.HULL_PER_MOTE_KEY, 10f).build();

    @BeforeEach
    void setUp() {
        when(ship.getMaxHitpoints()).thenReturn(1000f);
        when(ship.getHitpoints()).thenReturn(500f);
    }

    @Test
    void repairsHullForEachMoteSpentSinceTheLastFrame() {
        FakeStardust.Swarm swarm = stardust.give(ship, 20);
        DreamEaterListener listener = new DreamEaterListener(ship, stardust);
        listener.advance(0.1f);

        swarm.activeMotes = 15;
        listener.advance(0.1f);

        verify(ship).setHitpoints(550f);
    }

    @Test
    void neverRepairsPastMaximumHull() {
        when(ship.getHitpoints()).thenReturn(990f);
        FakeStardust.Swarm swarm = stardust.give(ship, 20);
        DreamEaterListener listener = new DreamEaterListener(ship, stardust);
        listener.advance(0.1f);

        swarm.activeMotes = 15;
        listener.advance(0.1f);

        verify(ship).setHitpoints(1000f);
    }

    @Test
    void motesTrimmedDownToTheCeilingRepairNothing() {
        FakeStardust.Swarm swarm = stardust.give(ship, 40);
        swarm.moteCeiling = 30;
        DreamEaterListener listener = new DreamEaterListener(ship, stardust);
        listener.advance(0.1f);

        swarm.activeMotes = 32;
        listener.advance(0.1f);

        verify(ship, never()).setHitpoints(anyFloat());
    }

    @Test
    void motesLostBelowTheCeilingStillCountAsSpent() {
        FakeStardust.Swarm swarm = stardust.give(ship, 40);
        swarm.moteCeiling = 30;
        DreamEaterListener listener = new DreamEaterListener(ship, stardust);
        listener.advance(0.1f);

        swarm.activeMotes = 25;
        listener.advance(0.1f);

        verify(ship).setHitpoints(550f);
    }

    @Test
    void regrowingMotesRepairsNothing() {
        FakeStardust.Swarm swarm = stardust.give(ship, 15);
        DreamEaterListener listener = new DreamEaterListener(ship, stardust);
        listener.advance(0.1f);

        swarm.activeMotes = 20;
        listener.advance(0.1f);

        verify(ship, never()).setHitpoints(anyFloat());
    }
}
