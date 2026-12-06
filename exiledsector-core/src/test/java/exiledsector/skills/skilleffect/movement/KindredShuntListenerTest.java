package exiledsector.skills.skilleffect.movement;

import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KindredShuntListenerTest {

    private static final float EPSILON = 1e-3f;

    @Test
    void theShuntWaitsForTheFlagshipToFallBelowTheThreshold() {
        assertTrue(KindredShuntListener.flagshipNeedsHelp(0.49f, 50f));
        assertFalse(KindredShuntListener.flagshipNeedsHelp(0.5f, 50f));
        assertFalse(KindredShuntListener.flagshipNeedsHelp(0.1f, 0f));
    }

    @Test
    void theShipArrivesOnItsOwnSideOfTheFlagship() {
        Vector2f arrival = KindredShuntListener.arrivalPoint(new Vector2f(100f, 100f), 200f, new Vector2f(100f, 5000f), 50f);

        assertEquals(100f, arrival.x, EPSILON);
        assertEquals(100f + 200f + 50f + KindredShuntListener.ARRIVAL_GAP, arrival.y, EPSILON);
    }

    @Test
    void arrivalFluxNeverOverloadsTheShip() {
        assertEquals(1000f * KindredShuntListener.HARD_FLUX_PERCENT / 100f, KindredShuntListener.hardFluxToBuild(1000f, 0f), EPSILON);
        assertEquals(99f, KindredShuntListener.hardFluxToBuild(1000f, 900f), EPSILON);
        assertEquals(0f, KindredShuntListener.hardFluxToBuild(1000f, 1000f), EPSILON);
    }
}
