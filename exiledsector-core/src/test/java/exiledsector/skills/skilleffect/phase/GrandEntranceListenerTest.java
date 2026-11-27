package exiledsector.skills.skilleffect.phase;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GrandEntranceListenerTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void theEntranceCountsRealSecondsWhileTimeFlowIsRaised() {
        assertEquals(0.5f, GrandEntranceListener.realSeconds(1f, 2f), EPSILON);
        assertEquals(1f, GrandEntranceListener.realSeconds(1f, 0f), EPSILON);
    }
}
