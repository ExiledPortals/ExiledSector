package exiledsector.effects;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetSweepBudgetTest {

    private static final long MILLI = 1_000_000L;

    private final AtomicLong clockNanos = new AtomicLong();
    private final NpcFleetSweepScript.GenerationBudget budget = new NpcFleetSweepScript.GenerationBudget(clockNanos::get);

    @Test
    void generationNeverStopsWhileNoTimePasses() {
        budget.startSpending();
        for (int step = 0; step < 100; step++) {
            assertTrue(budget.allowsGeneration());
        }
        budget.stopSpending();
    }

    @Test
    void aSecondSweepInTheSameFrameWaitsUntilTheBudgetRefills() {
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
        clockNanos.set(2 * MILLI + MILLI / 10);
        assertFalse(budget.allowsGeneration());
        budget.stopSpending();

        clockNanos.addAndGet(MILLI / 10);
        budget.startSpending();
        assertFalse(budget.allowsGeneration());
        budget.stopSpending();

        clockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
    }

    @Test
    void anOverrunIsPaidBackBeforeGenerationResumes() {
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
        clockNanos.set(10 * MILLI);
        budget.stopSpending();

        int framesWaited = 0;
        boolean allowed = false;
        while (!allowed) {
            clockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
            budget.startSpending();
            allowed = budget.allowsGeneration();
            budget.stopSpending();
            framesWaited++;
            assertTrue(framesWaited < 20);
        }
        assertTrue(framesWaited >= 4, "waited " + framesWaited + " frames");
    }

    @Test
    void aVeryLongPauseDuringGenerationOnlyHoldsItBackBriefly() {
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
        clockNanos.set(3_600_000 * MILLI);
        budget.stopSpending();

        int framesWaited = 0;
        boolean allowed = false;
        while (!allowed) {
            clockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
            budget.startSpending();
            allowed = budget.allowsGeneration();
            budget.stopSpending();
            framesWaited++;
            assertTrue(framesWaited <= 10, "still waiting after " + framesWaited + " frames");
        }
    }
}
