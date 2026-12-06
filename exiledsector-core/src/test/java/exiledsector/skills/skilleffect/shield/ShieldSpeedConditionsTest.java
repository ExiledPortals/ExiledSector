package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShieldSpeedConditionsTest {

    private static ShipAPI moving(float velocityX, float velocityY, float topSpeed) {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getVelocity()).thenReturn(new Vector2f(velocityX, velocityY));
        when(ship.getMaxSpeedWithoutBoost()).thenReturn(topSpeed);
        when(ship.getMaxSpeed()).thenReturn(topSpeed * 2f);
        return ship;
    }

    private static float diagonal(float speed) {
        return speed / (float) Math.sqrt(2.0);
    }

    @Test
    void movingFasterThanTheShareOfUnboostedTopSpeedCountsInAnyDirection() {
        float fastSpeed = ShieldSkillEffect.FAST_TOP_SPEED_SHARE * 100f;
        assertTrue(ShieldSkillEffect.isMovingFast(moving(fastSpeed + 5f, 0f, 100f)));
        assertTrue(ShieldSkillEffect.isMovingFast(moving(-diagonal(fastSpeed + 10f), -diagonal(fastSpeed + 10f), 100f)));
        assertFalse(ShieldSkillEffect.isMovingFast(moving(fastSpeed, 0f, 100f)));
        assertFalse(ShieldSkillEffect.isMovingFast(moving(diagonal(fastSpeed * 0.2f), diagonal(fastSpeed * 0.2f), 100f)));
    }

    @Test
    void movingSlowerThanTheShareOfUnboostedTopSpeedCountsInAnyDirection() {
        float slowSpeed = ShieldSkillEffect.SLOW_TOP_SPEED_SHARE * 100f;
        assertTrue(ShieldSkillEffect.isMovingSlowly(moving(slowSpeed / 2f, 0f, 100f)));
        assertTrue(ShieldSkillEffect.isMovingSlowly(moving(-diagonal(slowSpeed * 0.85f), diagonal(slowSpeed * 0.85f), 100f)));
        assertFalse(ShieldSkillEffect.isMovingSlowly(moving(slowSpeed, 0f, 100f)));
        assertFalse(ShieldSkillEffect.isMovingSlowly(moving(0f, -slowSpeed * 4f, 100f)));
    }

    @Test
    void aShipThatCannotMoveNeverCounts() {
        assertFalse(ShieldSkillEffect.isMovingFast(moving(5f, 0f, 0f)));
        assertFalse(ShieldSkillEffect.isMovingSlowly(moving(0f, 0f, 0f)));
    }
}
