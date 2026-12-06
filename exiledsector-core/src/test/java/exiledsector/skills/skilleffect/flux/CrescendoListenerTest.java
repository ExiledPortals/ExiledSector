package exiledsector.skills.skilleffect.flux;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrescendoListenerTest {

    @Test
    void aStackBuildsForEveryIntervalUpToTheMaximum() {
        float interval = CrescendoListener.SECONDS_PER_STACK;
        assertEquals(0, CrescendoListener.stacks(interval * 0.98f));
        assertEquals(1, CrescendoListener.stacks(interval));
        assertEquals(3, CrescendoListener.stacks(interval * 3.4f));
        assertEquals(CrescendoListener.MAX_STACKS, CrescendoListener.stacks(interval * (CrescendoListener.MAX_STACKS + 5)));
        assertEquals(0, CrescendoListener.stacks(-1f));
    }
}
