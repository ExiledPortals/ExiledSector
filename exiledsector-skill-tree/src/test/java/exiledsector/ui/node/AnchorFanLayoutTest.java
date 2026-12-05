package exiledsector.ui.node;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnchorFanLayoutTest {

    private static final float SLOT_SIZE = 56f;
    private static final float SLOT_GAP = 16f;
    private static final float MINIMUM_RADIUS = 90f;

    @Test
    void aFewSlotsKeepTheMinimumRadius() {
        assertEquals(MINIMUM_RADIUS, AnchorFanLayout.radius(1, SLOT_SIZE, SLOT_GAP, MINIMUM_RADIUS));
        assertEquals(MINIMUM_RADIUS, AnchorFanLayout.radius(3, SLOT_SIZE, SLOT_GAP, MINIMUM_RADIUS));
    }

    @Test
    void theRadiusGrowsWithEachExtraType() {
        float eight = AnchorFanLayout.radius(8, SLOT_SIZE, SLOT_GAP, MINIMUM_RADIUS);
        float twelve = AnchorFanLayout.radius(12, SLOT_SIZE, SLOT_GAP, MINIMUM_RADIUS);
        assertTrue(eight > MINIMUM_RADIUS);
        assertTrue(twelve > eight);
    }

    @Test
    void neighbouringSlotsNeverOverlap() {
        for (int slotCount = 2; slotCount <= 20; slotCount++) {
            float fanRadius = AnchorFanLayout.radius(slotCount, SLOT_SIZE, SLOT_GAP, MINIMUM_RADIUS);
            double step = AnchorFanLayout.angleRadians(0, slotCount) - AnchorFanLayout.angleRadians(1, slotCount);
            double neighbourDistance = 2 * fanRadius * Math.sin(step / 2);
            assertTrue(neighbourDistance >= SLOT_SIZE + SLOT_GAP - 0.01, "slots " + slotCount);
        }
    }

    @Test
    void theFirstSlotSitsAtTheTopAndTheRestGoClockwise() {
        assertEquals(Math.PI / 2, AnchorFanLayout.angleRadians(0, 4), 1e-9);
        assertEquals(0, AnchorFanLayout.angleRadians(1, 4), 1e-9);
        assertEquals(-Math.PI / 2, AnchorFanLayout.angleRadians(2, 4), 1e-9);
    }
}
