package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentDialogTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);

    private void openDialog() {
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);
    }

    @Test
    void everythingIsNullWithoutASectorCampaignUiOrDialog() {
        game.global().when(Global::getSector).thenReturn(null);
        assertNull(CurrentDialog.campaignUiOrNull());
        assertNull(CurrentDialog.orNull());
        assertNull(CurrentDialog.targetOrNull());
        assertNull(CurrentDialog.textPanelOrNull());
        assertNull(CurrentDialog.pluginContextOrNull());
        assertFalse(CurrentDialog.isOpen(null));

        game.global().when(Global::getSector).thenReturn(game.sector());
        assertNull(CurrentDialog.orNull());
        CampaignUIAPI campaignUi = game.campaignUI();
        assertEquals(campaignUi, CurrentDialog.campaignUiOrNull());
        assertNull(CurrentDialog.orNull());
        assertFalse(CurrentDialog.isOpen(game.sector()));
        assertNull(CurrentDialog.encounterContextOrNull());
    }

    @Test
    void theOpenDialogGivesItsTargetAndTextPanel() {
        SectorEntityToken target = mock(SectorEntityToken.class);
        TextPanelAPI textPanel = mock(TextPanelAPI.class);
        openDialog();
        when(dialog.getInteractionTarget()).thenReturn(target);
        when(dialog.getTextPanel()).thenReturn(textPanel);

        assertEquals(dialog, CurrentDialog.orNull());
        assertTrue(CurrentDialog.isOpen(game.sector()));
        assertEquals(target, CurrentDialog.targetOrNull());
        assertEquals(textPanel, CurrentDialog.textPanelOrNull());
    }

    @Test
    void anExplicitSectorIsReadInsteadOfTheGlobalOne() {
        SectorAPI otherSector = mock(SectorAPI.class);
        CampaignUIAPI campaignUi = mock(CampaignUIAPI.class);
        SectorEntityToken target = mock(SectorEntityToken.class);
        when(otherSector.getCampaignUI()).thenReturn(campaignUi);
        when(campaignUi.getCurrentInteractionDialog()).thenReturn(dialog);
        when(dialog.getInteractionTarget()).thenReturn(target);

        assertNull(CurrentDialog.orNull());
        assertEquals(dialog, CurrentDialog.orNull(otherSector));
        assertEquals(target, CurrentDialog.targetOrNull(otherSector));
        assertNull(CurrentDialog.targetOrNull(null));
    }

    @Test
    void onlyAFleetEncounterCountsAsTheEncounterContext() {
        InteractionDialogPlugin dialogPlugin = mock(InteractionDialogPlugin.class);
        openDialog();
        assertNull(CurrentDialog.pluginContextOrNull());

        when(dialog.getPlugin()).thenReturn(dialogPlugin);
        Object otherContext = new Object();
        when(dialogPlugin.getContext()).thenReturn(otherContext);
        assertEquals(otherContext, CurrentDialog.pluginContextOrNull());
        assertNull(CurrentDialog.encounterContextOrNull());

        FleetEncounterContext encounterContext = mock(FleetEncounterContext.class);
        when(dialogPlugin.getContext()).thenReturn(encounterContext);
        assertEquals(encounterContext, CurrentDialog.encounterContextOrNull());
    }
}
