package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullLossLungeListenerTest {

    private static ShipAPI ship(float speedPercent) {
        return TestShip.ship("ship").dynamic(HullLossLungeListener.SPEED_PERCENT_KEY, speedPercent)
                .stat(MutableShipStatsAPI::getMaxSpeed, 100f).build();
    }

    private static void loseHullTo(ShipAPI ship, HullLossLungeListener listener, float hullLevel) {
        ship.setHitpoints(hullLevel * ship.getMaxHitpoints());
        listener.advance(0.1f);
    }

    @Test
    void losingAShareOfMaximumHullStartsTheBurst() {
        ShipAPI ship = ship(25f);
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> false);
        listener.advance(0.1f);

        loseHullTo(ship, listener, 0.95f);
        assertFalse(listener.bursting());
        loseHullTo(ship, listener, 0.9f);

        assertTrue(listener.bursting());
        assertEquals(125f, ship.getMutableStats().getMaxSpeed().getModifiedValue(), 1e-4f);
    }

    @Test
    void theBurstEndsAndTheNextWaitsForTheCooldown() {
        ShipAPI ship = ship(25f);
        MutableStat topSpeed = ship.getMutableStats().getMaxSpeed();
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> false);
        listener.advance(0.1f);
        loseHullTo(ship, listener, 0.9f);

        listener.advance(HullLossLungeListener.BURST_SECONDS);
        assertFalse(listener.bursting());
        assertEquals(100f, topSpeed.getModifiedValue(), 1e-4f);

        loseHullTo(ship, listener, 0.7f);
        assertFalse(listener.bursting());

        listener.advance(HullLossLungeListener.COOLDOWN_SECONDS);
        loseHullTo(ship, listener, 0.6f);
        assertTrue(listener.bursting());
    }

    @Test
    void aShipDeployedDamagedMeasuresLossFromItsDeploymentHull() {
        ShipAPI ship = ship(25f);
        ship.setHitpoints(500f);
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> false);

        listener.advance(0.1f);

        assertFalse(listener.bursting());
    }

    @Test
    void theBurstWaitsWhileTheMantleLunges() {
        ShipAPI ship = ship(25f);
        AtomicBoolean mantleLunging = new AtomicBoolean(true);
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> mantleLunging.get());
        listener.advance(0.1f);

        loseHullTo(ship, listener, 0.85f);
        assertFalse(listener.bursting());

        mantleLunging.set(false);
        listener.advance(0.1f);
        assertTrue(listener.bursting());
    }
}
