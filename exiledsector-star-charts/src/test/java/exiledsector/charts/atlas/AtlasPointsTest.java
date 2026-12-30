package exiledsector.charts.atlas;

import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtlasPointsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        ChartTiers.register(ChartTables.csvRows(ChartTiers.PATH));
    }

    @Test
    void aSystemCompletedOnAHigherTierEarnsItsPointAndReleasesTheHeldOnes() {
        AtlasState state = new AtlasState(TestBorders.SEED);
        AtlasGenerator generator = TestBorders.generator(state);
        state.addAtlasPoints(40);
        state.clearTier(3);
        assertEquals(33, AtlasPoints.available(state));

        AtlasProgress.complete(generator, state, new AtlasCell(2, 0), 6);

        assertEquals(41, state.earnedAtlasPoints());
        assertEquals(41, AtlasPoints.available(state));
    }
}
