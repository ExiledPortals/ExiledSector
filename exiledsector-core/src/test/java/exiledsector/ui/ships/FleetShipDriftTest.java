package exiledsector.ui.ships;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FleetShipDriftTest {

    private static final float TOLERANCE = 0.001f;
    private static final float FRAME_SECONDS = 1f / 60f;

    @Test
    void shipsSpreadFurtherTheSmallerTheyAreAndALoneLargestShipSitsInTheMiddle() {
        assertEquals(0f, FleetShipDrift.maxOffset(40f, 5f, 5f, true), TOLERANCE);
        assertEquals(20f, FleetShipDrift.maxOffset(40f, 5f, 5f, false), TOLERANCE);
        assertEquals(36f, FleetShipDrift.maxOffset(40f, 5f, 1f, false), TOLERANCE);
    }

    @Test
    void shipsDriftWithinTheirOffsetAndTurnToTheFleetsFacing() {
        FleetShipDrift drift = new FleetShipDrift(FleetShipDrift.HullMotion.of(HullSize.FRIGATE), 30f, 0f, new Random(11L));
        for (int frame = 0; frame < 60 * 120; frame++) {
            drift.advance(FRAME_SECONDS, 90f);
            assertTrue(Math.hypot(drift.offsetX(), drift.offsetY()) <= 30f * 1.5f, "drifted to " + Math.hypot(drift.offsetX(), drift.offsetY()));
        }
        assertEquals(90f, drift.facingDeg(), TOLERANCE);
    }

    @Test
    void aCentredShipStaysAtTheCentre() {
        FleetShipDrift drift = new FleetShipDrift(FleetShipDrift.HullMotion.of(HullSize.CAPITAL_SHIP), 0f, 0f, new Random(5L));
        for (int frame = 0; frame < 600; frame++) {
            drift.advance(FRAME_SECONDS, 0f);
        }
        assertEquals(0f, drift.offsetX(), TOLERANCE);
        assertEquals(0f, drift.offsetY(), TOLERANCE);
    }

    @Test
    void turnsTakeTheShortWayRound() {
        assertEquals(20f, FleetShipDrift.shortestTurn(350f, 10f), TOLERANCE);
        assertEquals(-20f, FleetShipDrift.shortestTurn(10f, 350f), TOLERANCE);
        assertEquals(-90f, FleetShipDrift.shortestTurn(-180f, 90f), TOLERANCE);
    }
}
