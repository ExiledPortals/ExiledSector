package exiledsector.compat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuardedTest {

    private final List<String> failures = new ArrayList<>();

    private void failed(String what, Throwable cause) {
        failures.add(what + ": " + cause.getMessage());
    }

    @Test
    void aStepThatWorksReportsNothing() {
        List<String> done = new ArrayList<>();

        assertTrue(Guarded.run(this::failed, "work", () -> done.add("worked")));

        assertEquals(List.of("worked"), done);
        assertTrue(failures.isEmpty());
    }

    @Test
    void aThrowingStepIsReportedAndContained() {
        assertFalse(Guarded.run(this::failed, "break", () -> {
            throw new IllegalStateException("broken");
        }));

        assertEquals(List.of("break: broken"), failures);
    }

    @Test
    void aMissingEngineMemberIsContainedToo() {
        assertFalse(Guarded.run(this::failed, "link", () -> {
            throw new NoSuchMethodError("gone");
        }));

        assertEquals(List.of("link: gone"), failures);
    }

    @Test
    void aFailedGetReturnsTheFallback() {
        assertEquals("kept", Guarded.get(this::failed, "answer", () -> "kept", "fallback"));
        assertEquals("fallback", Guarded.get(this::failed, "answer", () -> {
            throw new IllegalArgumentException("bad");
        }, "fallback"));

        assertEquals(List.of("answer: bad"), failures);
    }
}
