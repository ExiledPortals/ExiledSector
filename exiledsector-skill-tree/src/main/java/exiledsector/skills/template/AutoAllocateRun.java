package exiledsector.skills.template;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public final class AutoAllocateRun {

    public record Summary(int allocated) {
    }

    @FunctionalInterface
    public interface Bridge {
        Bridge NONE = unreachedSteps -> false;

        boolean allocateToward(List<TemplateStep> unreachedSteps);
    }

    private AutoAllocateRun() {
    }

    public static Summary run(List<TemplateStep> steps, Function<TemplateStep, StepVerdict> attempt, Bridge bridge, BooleanSupplier pointsLeft) {
        List<TemplateStep> passSteps = List.copyOf(steps);
        int allocatedCount = 0;
        while (true) {
            List<TemplateStep> deferredSteps = new ArrayList<>();
            boolean progressed = false;
            for (TemplateStep step : passSteps) {
                if (!pointsLeft.getAsBoolean()) {
                    return new Summary(allocatedCount);
                }
                StepVerdict verdict = attempt.apply(step);
                if (verdict == StepVerdict.ALLOCATE) {
                    allocatedCount++;
                    progressed = true;
                } else if (verdict == StepVerdict.NOT_ALLOCATABLE) {
                    deferredSteps.add(step);
                }
            }
            if (!pointsLeft.getAsBoolean()) {
                return new Summary(allocatedCount);
            }
            boolean bridged = !progressed && !deferredSteps.isEmpty() && bridge.allocateToward(deferredSteps);
            if (deferredSteps.isEmpty() || !progressed && !bridged) {
                return new Summary(allocatedCount);
            }
            if (bridged) {
                allocatedCount++;
            }
            passSteps = deferredSteps;
        }
    }
}
