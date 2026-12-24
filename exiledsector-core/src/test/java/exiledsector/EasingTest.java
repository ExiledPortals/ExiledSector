package exiledsector;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EasingTest {

    @Test
    void stepsTowardTheTargetAndStopsAtTheEnds() {
        assertEquals(0.75f, Easing.step(0.5f, true, 0.25f));
        assertEquals(0.25f, Easing.step(0.5f, false, 0.25f));
        assertEquals(1f, Easing.step(0.9f, true, 0.25f));
        assertEquals(0f, Easing.step(0.1f, false, 0.25f));
    }

    @Test
    void smoothEasesInAndOut() {
        assertEquals(0f, Easing.smooth(0f), 0.0001f);
        assertEquals(0.5f, Easing.smooth(0.5f), 0.0001f);
        assertEquals(1f, Easing.smooth(1f), 0.0001f);
        assertEquals(0.104f, Easing.smooth(0.2f), 0.0001f);
    }

    @Test
    void unitClampsIntoZeroToOne() {
        assertEquals(0f, Easing.unit(-0.5f));
        assertEquals(0.25f, Easing.unit(0.25f));
        assertEquals(1f, Easing.unit(3f));
    }

    @Test
    void lerpMovesTheShareOfTheWayFromStartToEnd() {
        assertEquals(10f, Easing.lerp(10f, 20f, 0f));
        assertEquals(12.5f, Easing.lerp(10f, 20f, 0.25f));
        assertEquals(20f, Easing.lerp(10f, 20f, 1f));
    }

    @Test
    void easeOutStartsFastAndSettlesAtOne() {
        assertEquals(0f, Easing.easeOut(0f));
        assertEquals(0.75f, Easing.easeOut(0.5f));
        assertEquals(1f, Easing.easeOut(1f));
    }
}
