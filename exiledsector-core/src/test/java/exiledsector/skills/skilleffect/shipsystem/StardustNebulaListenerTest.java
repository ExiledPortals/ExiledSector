package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.NightcrossStardust;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class StardustNebulaListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private final FakeStardust stardust = new FakeStardust();

    private static ShipAPI ship(boolean alive) {
        TestShip builder = TestShip.ship("gazer")
                .dynamic(StardustNebulaListener.MOTES_KEY, 30f)
                .dynamic(StardustNebulaListener.REGENERATION_PER_MINUTE_KEY, 60f);
        ShipAPI ship = alive ? builder.build() : builder.dead().build();
        ship.getMutableStats().getDynamic().getStat(NightcrossStardust.CAPACITY_STAT).setBaseValue(1.5f);
        ship.getMutableStats().getDynamic().getStat(NightcrossStardust.REGENERATION_STAT).setBaseValue(2f);
        return ship;
    }

    private static void automate(ShipAPI ship) {
        ship.getVariant().addMod("automated");
    }

    @Test
    void createsTheSwarmAndMaintainsItsCapacityAndRegenerationScaledByTheStardustStats() {
        ShipAPI ship = ship(true);
        automate(ship);

        new StardustNebulaListener(ship, stardust).advance(0.1f);

        FakeStardust.Swarm swarm = stardust.swarmOf(ship);
        assertEquals(45, swarm.maintainedMotes);
        assertEquals(2f, swarm.regenerationPerSecond, 1e-4f);
    }

    @Test
    void regeneratesMoreSlowlyOnACrewedShip() {
        ShipAPI ship = ship(true);

        new StardustNebulaListener(ship, stardust).advance(0.1f);

        assertEquals(1f, stardust.swarmOf(ship).regenerationPerSecond, 1e-4f);
    }

    @Test
    void regeneratesMoreSlowlyAgainWhilePhased() {
        ShipAPI ship = ship(true);
        when(ship.isPhased()).thenReturn(true);

        new StardustNebulaListener(ship, stardust).advance(0.1f);

        assertEquals(0.5f, stardust.swarmOf(ship).regenerationPerSecond, 1e-4f);
    }

    @Test
    void anAutomatedShipLosesOnlyThePhasedShare() {
        assertEquals(0.5f, StardustNebulaListener.regenerationMult(false, true), 1e-4f);
        assertEquals(1f, StardustNebulaListener.regenerationMult(false, false), 1e-4f);
    }

    @Test
    void leavesDeadShipsWithoutASwarm() {
        ShipAPI ship = ship(false);

        new StardustNebulaListener(ship, stardust).advance(0.1f);

        assertNull(stardust.swarmOf(ship));
    }
}
