package exiledsector.skills.skilleffect.phase;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GrandEntranceListenerTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void theEntranceCountsRealSecondsWhileTimeFlowIsRaised() {
        assertEquals(0.5f, GrandEntranceListener.realSeconds(1f, 2f, 1f), EPSILON);
        assertEquals(1f, GrandEntranceListener.realSeconds(1f, 0f, 1f), EPSILON);
    }

    @Test
    void thePlayersEntranceCountsRealSecondsWhileTheBattleSlowsAroundIt() {
        assertEquals(1f, GrandEntranceListener.realSeconds(1f, 3f, 1f / 3f), EPSILON);
    }
}
