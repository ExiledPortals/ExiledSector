package exiledsector.skills.skilleffect.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FadeTest {

    @Test
    void stepsTowardTheTargetAndStopsAtTheEnds() {
        assertEquals(0.75f, Fade.step(0.5f, true, 0.25f));
        assertEquals(0.25f, Fade.step(0.5f, false, 0.25f));
        assertEquals(1f, Fade.step(0.9f, true, 0.25f));
        assertEquals(0f, Fade.step(0.1f, false, 0.25f));
    }

    @Test
    void smoothEasesInAndOut() {
        assertEquals(0f, Fade.smooth(0f), 0.0001f);
        assertEquals(0.5f, Fade.smooth(0.5f), 0.0001f);
        assertEquals(1f, Fade.smooth(1f), 0.0001f);
        assertEquals(0.104f, Fade.smooth(0.2f), 0.0001f);
    }

    @Test
    void unitClampsIntoZeroToOne() {
        assertEquals(0f, Fade.unit(-0.5f));
        assertEquals(0.25f, Fade.unit(0.25f));
        assertEquals(1f, Fade.unit(3f));
    }

    @Test
    void lerpMovesTheShareOfTheWayFromStartToEnd() {
        assertEquals(10f, Fade.lerp(10f, 20f, 0f));
        assertEquals(12.5f, Fade.lerp(10f, 20f, 0.25f));
        assertEquals(20f, Fade.lerp(10f, 20f, 1f));
    }

    @Test
    void easeOutStartsFastAndSettlesAtOne() {
        assertEquals(0f, Fade.easeOut(0f));
        assertEquals(0.75f, Fade.easeOut(0.5f));
        assertEquals(1f, Fade.easeOut(1f));
    }
}
