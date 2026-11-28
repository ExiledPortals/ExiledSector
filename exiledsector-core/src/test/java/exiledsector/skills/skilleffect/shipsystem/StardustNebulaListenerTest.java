package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.compat.NightcrossStardust;
import exiledsector.skills.skilleffect.CombatEngineExtension;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StardustNebulaListenerTest {

    @RegisterExtension
    final CombatEngineExtension combat = new CombatEngineExtension();
    private final FakeStardust stardust = new FakeStardust();

    private ShipAPI ship(boolean alive) {
        CombatTestShips.ShipBuilder builder = CombatTestShips.ship().id("gazer")
                .dynamic(StardustNebulaListener.MOTES_KEY, 30f)
                .dynamic(StardustNebulaListener.REGENERATION_PER_MINUTE_KEY, 60f);
        when(builder.dynamicStats().getValue(NightcrossStardust.CAPACITY_STAT)).thenReturn(1.5f);
        when(builder.dynamicStats().getValue(NightcrossStardust.REGENERATION_STAT)).thenReturn(2f);
        return alive ? builder.alive().build() : builder.build();
    }

    private static void automate(ShipAPI ship) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod("automated")).thenReturn(true);
        when(ship.getVariant()).thenReturn(variant);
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
