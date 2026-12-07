package exiledsector.compat;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class CompatTargetTest {

    private static final String FLAG = "$someone_dead";

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void aSectorFlagIsReadFromSectorMemory() {
        game.memory().set(FLAG, true);

        assertTrue(CompatTarget.sectorFlag(game.sector(), FLAG));
        assertFalse(CompatTarget.sectorFlag(game.sector(), "$other_flag"));
    }

    @Test
    void aMissingSectorOrMemoryReadsAsUnset() {
        assertFalse(CompatTarget.sectorFlag(null, FLAG));
        assertFalse(CompatTarget.sectorFlag(mock(SectorAPI.class), FLAG));
    }
}
