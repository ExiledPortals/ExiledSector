package exiledsector.compat;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import ruthless_sector.ModPlugin;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class RuthlessSectorCompatTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.enableMods(RuthlessSectorCompat.MOD_ID);
        playerSetting(true);
        ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES = true;
    }

    @AfterEach
    void tearDown() {
        ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES = true;
    }

    private void playerSetting(boolean gainReputation) {
        game.luna().set(RuthlessSectorCompat.MOD_ID, RuthlessSectorCompat.VICTORY_REPUTATION_SETTING, gainReputation);
    }

    @Test
    void victoryReputationIsOffInsideAChartAndBackOnOutside() {
        RuthlessSectorCompat.matchVictoryReputationTo(true);
        assertFalse(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);

        RuthlessSectorCompat.matchVictoryReputationTo(false);
        assertTrue(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);
    }

    @Test
    void aSettingsReloadInsideAChartIsSwitchedOffAgainAtTheNextEncounter() {
        RuthlessSectorCompat.matchVictoryReputationTo(true);
        ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES = true;

        RuthlessSectorCompat.matchVictoryReputationTo(true);

        assertFalse(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);
    }

    @Test
    void leavingAChartRestoresThePlayersOwnSetting() {
        playerSetting(false);
        RuthlessSectorCompat.matchVictoryReputationTo(true);

        RuthlessSectorCompat.matchVictoryReputationTo(false);

        assertFalse(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);
    }

    @Test
    void outsideChartsRuthlessSectorsValueIsLeftAlone() {
        ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES = false;

        RuthlessSectorCompat.matchVictoryReputationTo(false);

        assertFalse(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);
    }

    @Test
    void withoutRuthlessSectorNothingIsTouched() {
        when(game.modManager().isModEnabled(RuthlessSectorCompat.MOD_ID)).thenReturn(false);

        RuthlessSectorCompat.matchVictoryReputationTo(true);

        assertTrue(ModPlugin.GAIN_REPUTATION_FOR_IMPRESSIVE_VICTORIES);
    }

    @Test
    void theSwitchResolvesAgainstRuthlessSectorsField() {
        assertEquals(List.of(), RuthlessSectorCompat.missingFeatures());
    }
}
