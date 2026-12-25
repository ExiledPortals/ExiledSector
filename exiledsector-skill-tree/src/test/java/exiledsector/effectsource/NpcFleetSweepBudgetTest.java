package exiledsector.effectsource;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetSweepBudgetTest {

    private static final long BUDGET = NpcFleetSweepScript.GENERATION_BUDGET_NANOS;
    private static final long FRAME = NpcFleetSweepScript.BUDGET_REFILL_NANOS;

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
        clockNanos.set(BUDGET + BUDGET / 10);
        assertFalse(budget.allowsGeneration());
        budget.stopSpending();

        clockNanos.addAndGet(BUDGET / 20);
        budget.startSpending();
        assertFalse(budget.allowsGeneration());
        budget.stopSpending();

        clockNanos.addAndGet(FRAME);
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
    }

    @Test
    void anOverrunIsPaidBackBeforeGenerationResumes() {
        budget.startSpending();
        assertTrue(budget.allowsGeneration());
        clockNanos.set(5 * BUDGET);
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
        clockNanos.set(3_600_000_000_000L);
        budget.stopSpending();

        int framesWaited = 0;
        boolean allowed = false;
        while (!allowed) {
            clockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
            budget.startSpending();
            allowed = budget.allowsGeneration();
            budget.stopSpending();
            framesWaited++;
            assertTrue(framesWaited <= NpcFleetSweepScript.MAX_DEBT_NANOS / BUDGET + 2, "still waiting after " + framesWaited + " frames");
        }
    }
}
