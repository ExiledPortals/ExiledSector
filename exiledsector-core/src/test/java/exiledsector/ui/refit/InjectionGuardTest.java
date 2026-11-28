package exiledsector.ui.refit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InjectionGuardTest {

    @Test
    void staysOffAfterTheFirstFailureUntilReset() {
        InjectionGuard guard = new InjectionGuard(InjectionGuardTest.class, "[ExiledSector] Test injection failed");
        assertFalse(guard.failed());
        guard.disable(new IllegalStateException("broken"));
        assertTrue(guard.failed());
        guard.reset();
        assertFalse(guard.failed());
    }
}
