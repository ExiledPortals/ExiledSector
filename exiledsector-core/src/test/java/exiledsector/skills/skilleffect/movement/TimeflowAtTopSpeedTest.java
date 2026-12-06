package exiledsector.skills.skilleffect.movement;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TimeflowAtTopSpeedTest {

    private static ShipAPI ship(float topSpeed, float speed) {
        return ship(topSpeed, topSpeed, speed);
    }

    private static ShipAPI ship(float unboostedTopSpeed, float boostedTopSpeed, float speed) {
        ShipAPI ship = TestShip.ship().velocity(speed, 0f).build();
        when(ship.getMaxSpeedWithoutBoost()).thenReturn(unboostedTopSpeed);
        when(ship.getMaxSpeed()).thenReturn(boostedTopSpeed);
        return ship;
    }

    @Test
    void aShipCountsAsAtTopSpeedFromNinetyFivePercentOfIt() {
        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(100f, 100f)));
        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(100f, 95f)));
        assertFalse(MovementSkillEffect.isAtTopSpeed(ship(100f, 90f)));
        assertFalse(MovementSkillEffect.isAtTopSpeed(ship(0f, 0f)));
    }

    @Test
    void theZeroFluxBoostDoesNotRaiseTheTopSpeedToReach() {
        assertTrue(MovementSkillEffect.isAtTopSpeed(ship(100f, 150f, 95f)));
        assertFalse(MovementSkillEffect.isAtTopSpeed(ship(100f, 150f, 90f)));
    }

    @Test
    void timeflowRisesOnlyWhileAtTopSpeed() {
        ShipAPI cruising = ship(100f, 100f);
        ShipAPI turning = ship(100f, 40f);
        MutableStat cruisingTime = cruising.getMutableStats().getTimeMult();
        MutableStat turningTime = turning.getMutableStats().getTimeMult();

        MovementSkillEffect.TIMEFLOW_AT_TOP_SPEED_PERCENT.advanceInCombat(cruising, "frame", 4f);
        MovementSkillEffect.TIMEFLOW_AT_TOP_SPEED_PERCENT.advanceInCombat(turning, "frame", 4f);

        assertEquals(4f, cruisingTime.getPercentStatMod("frame").getValue(), 1e-4f);
        assertNull(turningTime.getPercentStatMod("frame"));
    }
}
