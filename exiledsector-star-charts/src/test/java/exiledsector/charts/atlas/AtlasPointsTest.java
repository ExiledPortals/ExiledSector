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
    void eachBandOfChartTiersCapsTheAtlasSkillPoints() {
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(33, ChartTiers.atlasPointCap(tier), "tier " + tier);
        }
        for (int tier = 6; tier <= 10; tier++) {
            assertEquals(66, ChartTiers.atlasPointCap(tier), "tier " + tier);
        }
        for (int tier = 11; tier <= ChartTiers.HIGHEST_TIER; tier++) {
            assertEquals(AtlasState.MAX_ATLAS_SKILL_POINTS, ChartTiers.atlasPointCap(tier), "tier " + tier);
        }
    }

    @Test
    void pointsPastTheHighestCompletedTiersCapAreHeld() {
        AtlasState state = new AtlasState(1L);
        state.addAtlasPoints(50);
        state.clearTier(2);
        state.clearTier(5);

        assertEquals(50, state.earnedAtlasPoints());
        assertEquals(33, AtlasPoints.cap(state));
        assertEquals(33, AtlasPoints.available(state));
        assertEquals(17, AtlasPoints.held(state));
        assertEquals(6, AtlasPoints.releaseTier(state));
    }

    @Test
    void completingAChartInAHigherBandReleasesTheHeldPoints() {
        AtlasState state = new AtlasState(1L);
        state.addAtlasPoints(80);
        state.clearTier(4);

        state.clearTier(7);

        assertEquals(66, AtlasPoints.available(state));
        assertEquals(14, AtlasPoints.held(state));
        assertEquals(11, AtlasPoints.releaseTier(state));

        state.clearTier(11);

        assertEquals(80, AtlasPoints.available(state));
        assertEquals(0, AtlasPoints.held(state));
        assertEquals(AtlasPoints.NO_RELEASE_TIER, AtlasPoints.releaseTier(state));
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

    @Test
    void theLowestBandIsOpenBeforeAnyChartIsCompleted() {
        AtlasState state = new AtlasState(1L);
        state.addAtlasPoints(40);

        assertEquals(33, AtlasPoints.available(state));
        assertEquals(7, AtlasPoints.held(state));
    }
}
