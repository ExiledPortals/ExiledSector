package exiledsector.ui.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoloTransitionTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void contentOnlyAppearsAfterTheFrameHasUnfolded() {
        HoloTransition transition = new HoloTransition();
        transition.open();

        transition.advance(0.01f);
        assertTrue(transition.backdropAlpha() > 0f && transition.backdropAlpha() < 1f, "backdrop " + transition.backdropAlpha());
        assertEquals(0f, transition.contentAlpha(), EPSILON);
        assertTrue(transition.isAnimating());

        transition.advance(1f);
        assertEquals(1f, transition.contentAlpha(), EPSILON);
        assertFalse(transition.isAnimating());
    }

    @Test
    void closingPlaysBackwardsAndStaysVisibleUntilItFinishes() {
        HoloTransition transition = new HoloTransition();
        transition.open();
        transition.advance(1f);

        transition.close();
        transition.advance(0.11f);
        assertTrue(transition.isVisible());
        assertFalse(transition.isFullyClosed());

        transition.advance(1f);
        assertTrue(transition.isFullyClosed());
        assertFalse(transition.isVisible());
    }

    @Test
    void reopeningMidCloseContinuesFromWhereItWas() {
        HoloTransition transition = new HoloTransition();
        transition.open();
        transition.advance(1f);
        transition.close();
        transition.advance(0.11f);
        float midway = transition.backdropAlpha();

        transition.open();
        transition.advance(0f);

        assertEquals(midway, transition.backdropAlpha(), EPSILON);
        assertTrue(transition.isAnimating());
    }
}
