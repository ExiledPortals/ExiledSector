package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TimeflowAtTopSpeedTest {

    private static final float TOP_SPEED = 100f;
    private static final float SHARE_SPEED = TOP_SPEED * MovementSkillEffect.TOP_SPEED_SHARE;

    private static ShipAPI ship(float unboostedTopSpeed, float boostedTopSpeed, float speed) {
        ShipAPI ship = TestShip.ship().velocity(speed, 0f).build();
        when(ship.getMaxSpeedWithoutBoost()).thenReturn(unboostedTopSpeed);
        when(ship.getMaxSpeed()).thenReturn(boostedTopSpeed);
        return ship;
    }

    @Test
    void aShipCountsAsAtTopSpeedFromItsShareOfIt() {
        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(TOP_SPEED, TOP_SPEED, TOP_SPEED)));
        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(TOP_SPEED, TOP_SPEED, SHARE_SPEED)));
        assertFalse(MovementSkillEffect.isAtTopSpeed(ship(TOP_SPEED, TOP_SPEED, SHARE_SPEED - 1f)));
    }

    @Test
    void theZeroFluxBoostDoesNotRaiseTheTopSpeedToReach() {
        float boostedTopSpeed = TOP_SPEED * 1.5f;

        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(TOP_SPEED, boostedTopSpeed, SHARE_SPEED)));
        assertFalse(MovementSkillEffect.isAtTopSpeed(ship(TOP_SPEED, boostedTopSpeed, SHARE_SPEED - 1f)));
    }
}
