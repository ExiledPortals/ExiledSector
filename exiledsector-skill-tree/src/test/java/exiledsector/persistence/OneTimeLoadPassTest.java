package exiledsector.persistence;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OneTimeLoadPassTest {

    private static final String DONE_KEY = "exiledSector_testPassDone";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aPassRunsOnceAndSetsItsFlag() {
        AtomicInteger runs = new AtomicInteger();

        OneTimeLoadPass.runOnce(game.sector(), DONE_KEY, "Test Pass", runs::incrementAndGet);
        OneTimeLoadPass.runOnce(game.sector(), DONE_KEY, "Test Pass", runs::incrementAndGet);

        assertEquals(1, runs.get());
        assertEquals(Boolean.TRUE, game.persistentData().get(DONE_KEY));
    }

    @Test
    void aFailingPassIsLoggedInsteadOfAbortingTheLoadAndStillSetsItsFlag() {
        assertDoesNotThrow(() -> OneTimeLoadPass.runOnce(game.sector(), DONE_KEY, "Test Pass", () -> {
            throw new IllegalStateException("malformed record");
        }));

        assertEquals(Boolean.TRUE, game.persistentData().get(DONE_KEY));
    }

    @Test
    void noSectorRunsNothing() {
        AtomicInteger runs = new AtomicInteger();

        OneTimeLoadPass.runOnce(null, DONE_KEY, "Test Pass", runs::incrementAndGet);

        assertEquals(0, runs.get());
    }
}
