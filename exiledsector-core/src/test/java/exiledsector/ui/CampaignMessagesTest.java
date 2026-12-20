package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class CampaignMessagesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private CampaignUIAPI campaignUi;

    @BeforeEach
    void setUp() {
        campaignUi = game.campaignUI();
    }

    @Test
    void aPlainMessageKeepsItsPercentSignsBecauseTheEngineShowsItVerbatim() {
        CampaignMessages.plain("Hull +5% stronger", Color.WHITE);

        verify(campaignUi).addMessage("Hull +5% stronger", Color.WHITE);
    }

    @Test
    void aHighlightedMessageEscapesPercentSignsBecauseTheEngineFormatsIt() {
        CampaignMessages.highlighted("Relic +5% aboard Fleet", Color.WHITE, "Relic", "Fleet", Color.RED, Color.YELLOW);

        verify(campaignUi).addMessage("Relic +5%% aboard Fleet", Color.WHITE, "Relic", "Fleet", Color.RED, Color.YELLOW);
    }

    @Test
    void messagesAreDroppedQuietlyWithoutACampaignUi() {
        when(game.sector().getCampaignUI()).thenReturn(null);

        assertFalse(CampaignMessages.available());
        assertDoesNotThrow(() -> CampaignMessages.plain("text", Color.WHITE));
        assertDoesNotThrow(() -> CampaignMessages.highlighted("text", Color.WHITE, "a", "b", Color.RED, Color.RED));
    }

    @Test
    void messagesAreDroppedQuietlyWithoutASector() {
        game.global().when(Global::getSector).thenReturn(null);

        assertFalse(CampaignMessages.available());
        assertDoesNotThrow(() -> CampaignMessages.plain("text", Color.WHITE));
    }

    @Test
    void theCampaignUiIsAvailableWhileASectorIsLoaded() {
        assertTrue(CampaignMessages.available());
    }
}
