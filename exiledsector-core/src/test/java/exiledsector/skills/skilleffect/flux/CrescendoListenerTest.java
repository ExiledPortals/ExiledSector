package exiledsector.skills.skilleffect.flux;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrescendoListenerTest {

    @Test
    void aStackBuildsForEveryIntervalUpToTheMaximum() {
        assertEquals(0, CrescendoListener.stacks(4.9f));
        assertEquals(1, CrescendoListener.stacks(CrescendoListener.SECONDS_PER_STACK));
        assertEquals(3, CrescendoListener.stacks(17f));
        assertEquals(CrescendoListener.MAX_STACKS, CrescendoListener.stacks(1000f));
        assertEquals(0, CrescendoListener.stacks(-1f));
    }
}
