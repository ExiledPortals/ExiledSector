package exiledsector.ui.decoration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConvoyOrbitTest {

    private static final float STAR_RADIUS = 45f;
    private static final float START_DEGREES = -30f;

    @Test
    void theConvoyCirclesOutsideTheStarAtOneDistance() {
        for (float seconds = 0f; seconds < 120f; seconds += 0.7f) {
            float distance = (float) Math.hypot(ConvoyOrbit.xAt(STAR_RADIUS, START_DEGREES, seconds), ConvoyOrbit.yAt(STAR_RADIUS, START_DEGREES, seconds));
            assertEquals(STAR_RADIUS * ConvoyOrbit.ORBIT_SHARE, distance, 0.01f);
            assertTrue(distance - STAR_RADIUS * ConvoyOrbit.FLEET_SPREAD_SHARE > STAR_RADIUS);
        }
    }

    @Test
    void theAnimationClockWrappingAfterAnHourNeverMakesTheConvoyJump() {
        float hour = 3600f;
        assertEquals(0f, hour % ConvoyOrbit.SECONDS_PER_LAP, 0.0001f);
        assertEquals(ConvoyOrbit.xAt(STAR_RADIUS, START_DEGREES, 0f), ConvoyOrbit.xAt(STAR_RADIUS, START_DEGREES, hour), 0.01f);
        assertEquals(ConvoyOrbit.yAt(STAR_RADIUS, START_DEGREES, 0f), ConvoyOrbit.yAt(STAR_RADIUS, START_DEGREES, hour), 0.01f);
    }
}
