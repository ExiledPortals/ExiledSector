package exiledsector.loot;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.plugins.LevelupPlugin;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OutsideChartShareTest {

    private static final float HALFWAY_SHARE = (OutsideChartShare.SHARE_AT_LEVEL_ONE + 1f) / 2f;

    @Test
    void theShareRisesFromTheLevelOneShareToFullAtTheLevelCap() {
        assertEquals(OutsideChartShare.SHARE_AT_LEVEL_ONE, OutsideChartShare.at(1, 15), 1e-6f);
        assertEquals(HALFWAY_SHARE, OutsideChartShare.at(8, 15), 1e-6f);
        assertEquals(1f, OutsideChartShare.at(15, 15), 1e-6f);
        assertEquals(1f, OutsideChartShare.at(30, 15), 1e-6f);
        assertEquals(OutsideChartShare.SHARE_AT_LEVEL_ONE, OutsideChartShare.at(0, 15), 1e-6f);
        assertEquals(1f, OutsideChartShare.at(1, 1), 1e-6f);
    }

    @Test
    void theShareReadsThePlayersLevelAgainstTheGamesLevelCap() {
        try (TestGame game = TestGame.openInCampaign()) {
            MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
            when(playerStats.getLevel()).thenReturn(11);
            when(game.sector().getPlayerStats()).thenReturn(playerStats);
            LevelupPlugin levelupPlugin = mock(LevelupPlugin.class);
            when(levelupPlugin.getMaxLevel()).thenReturn(21);
            when(game.settings().getLevelupPlugin()).thenReturn(levelupPlugin);

            assertEquals(HALFWAY_SHARE, OutsideChartShare.current(), 1e-6f);
        }
    }

    @Test
    void withoutASectorTheShareIsTheLevelOneShare() {
        assertEquals(OutsideChartShare.SHARE_AT_LEVEL_ONE, OutsideChartShare.current(), 1e-6f);
    }
}
