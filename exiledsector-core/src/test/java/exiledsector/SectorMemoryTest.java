package exiledsector;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class SectorMemoryTest {

    private static final String FLAG = "$someone_dead";

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void aFlagIsReadFromSectorMemory() {
        game.memory().set(FLAG, true);

        assertTrue(SectorMemory.flag(game.sector(), FLAG));
        assertFalse(SectorMemory.flag(game.sector(), "$other_flag"));
    }

    @Test
    void aMissingSectorOrMemoryReadsAsUnset() {
        assertFalse(SectorMemory.flag(null, FLAG));
        assertFalse(SectorMemory.flag(mock(SectorAPI.class), FLAG));
    }

    @Test
    void raisingAFlagSetsItInSectorMemory() {
        SectorMemory.raise(game.sector(), FLAG);

        assertTrue(game.memory().getBoolean(FLAG));
    }

    @Test
    void raisingAFlagWithoutASectorOrMemoryDoesNothing() {
        assertDoesNotThrow(() -> SectorMemory.raise(null, FLAG));
        assertDoesNotThrow(() -> SectorMemory.raise(mock(SectorAPI.class), FLAG));
    }
}
