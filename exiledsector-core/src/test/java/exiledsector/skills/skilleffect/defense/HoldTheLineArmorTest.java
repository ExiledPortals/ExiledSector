package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class HoldTheLineArmorTest {

    private static final float TOP_SPEED = 200f;

    private static ShipAPI movingAt(float speed) {
        ShipAPI ship = TestShip.ship().velocity(speed, 0f).build();
        when(ship.getMaxSpeedWithoutBoost()).thenReturn(TOP_SPEED);
        return ship;
    }

    @Test
    void aShipHoldsStationOnlyBelowItsShareOfTopSpeed() {
        float thresholdSpeed = TOP_SPEED * HoldingStation.TOP_SPEED_FRACTION;

        assertTrue(HoldingStation.isHoldingStation(movingAt(thresholdSpeed - 5f)));
        assertFalse(HoldingStation.isHoldingStation(movingAt(thresholdSpeed + 5f)));
    }
}
