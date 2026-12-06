package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HullLossLungeListenerTest {

    private static ShipAPI ship(float speedPercent) {
        return TestShip.ship("ship").dynamic(HullLossLungeListener.SPEED_PERCENT_KEY, speedPercent)
                .stat(MutableShipStatsAPI::getMaxSpeed, 100f).build();
    }

    private static float topSpeed(ShipAPI ship) {
        return ship.getMutableStats().getMaxSpeed().getModifiedValue();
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

        float lossShare = HullLossLungeListener.HULL_LOSS_PERCENT / 100f;
        loseHullTo(ship, listener, 1f - lossShare / 2f);
        assertEquals(100f, topSpeed(ship), 1e-4f);
        loseHullTo(ship, listener, 1f - lossShare);

        assertEquals(125f, topSpeed(ship), 1e-4f);
    }

    @Test
    void theBurstEndsAndTheNextWaitsForTheCooldown() {
        ShipAPI ship = ship(25f);
        MutableStat topSpeed = ship.getMutableStats().getMaxSpeed();
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> false);
        listener.advance(0.1f);
        loseHullTo(ship, listener, 0.9f);

        listener.advance(HullLossLungeListener.BURST_SECONDS);
        assertEquals(100f, topSpeed.getModifiedValue(), 1e-4f);

        loseHullTo(ship, listener, 0.7f);
        assertEquals(100f, topSpeed(ship), 1e-4f);

        listener.advance(HullLossLungeListener.COOLDOWN_SECONDS);
        loseHullTo(ship, listener, 0.6f);
        assertEquals(125f, topSpeed(ship), 1e-4f);
    }

    @Test
    void aShipDeployedDamagedMeasuresLossFromItsDeploymentHull() {
        ShipAPI ship = ship(25f);
        ship.setHitpoints(500f);
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> false);

        listener.advance(0.1f);

        assertEquals(100f, topSpeed(ship), 1e-4f);
    }

    @Test
    void theBurstWaitsWhileTheMantleLunges() {
        ShipAPI ship = ship(25f);
        AtomicBoolean mantleLunging = new AtomicBoolean(true);
        HullLossLungeListener listener = new HullLossLungeListener(ship, lungingShip -> mantleLunging.get());
        listener.advance(0.1f);

        loseHullTo(ship, listener, 0.85f);
        assertEquals(100f, topSpeed(ship), 1e-4f);

        mantleLunging.set(false);
        listener.advance(0.1f);
        assertEquals(125f, topSpeed(ship), 1e-4f);
    }
}
