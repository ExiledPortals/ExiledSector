package exiledsector.compat;

import java.util.function.Supplier;

public final class Guarded {

    private Guarded() {
    }

    @FunctionalInterface
    public interface FailureReport {

        void failed(String what, Throwable cause);
    }

    public static boolean run(FailureReport report, String what, Runnable step) {
        try {
            step.run();
            return true;
        } catch (RuntimeException | LinkageError e) {
            report.failed(what, e);
            return false;
        }
    }

    public static <T> T get(FailureReport report, String what, Supplier<T> step, T fallback) {
        try {
            return step.get();
        } catch (RuntimeException | LinkageError e) {
            report.failed(what, e);
            return fallback;
        }
    }
}
