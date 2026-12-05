package exiledsector;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentDialogTest {

    private MockSector mockSector;
    private final CampaignUIAPI campaignUi = mock(CampaignUIAPI.class);
    private final InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    private void openDialog() {
        when(mockSector.sector.getCampaignUI()).thenReturn(campaignUi);
        when(campaignUi.getCurrentInteractionDialog()).thenReturn(dialog);
    }

    @Test
    void everythingIsNullWithoutASectorCampaignUiOrDialog() {
        mockSector.global.when(Global::getSector).thenReturn(null);
        assertNull(CurrentDialog.campaignUiOrNull());
        assertNull(CurrentDialog.orNull());
        assertNull(CurrentDialog.targetOrNull());
        assertNull(CurrentDialog.textPanelOrNull());
        assertNull(CurrentDialog.pluginContextOrNull());
        assertFalse(CurrentDialog.isOpen(null));

        mockSector.global.when(Global::getSector).thenReturn(mockSector.sector);
        assertNull(CurrentDialog.orNull());
        when(mockSector.sector.getCampaignUI()).thenReturn(campaignUi);
        assertEquals(campaignUi, CurrentDialog.campaignUiOrNull());
        assertNull(CurrentDialog.orNull());
        assertFalse(CurrentDialog.isOpen(mockSector.sector));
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
        assertTrue(CurrentDialog.isOpen(mockSector.sector));
        assertEquals(target, CurrentDialog.targetOrNull());
        assertEquals(textPanel, CurrentDialog.textPanelOrNull());
    }

    @Test
    void anExplicitSectorIsReadInsteadOfTheGlobalOne() {
        SectorAPI otherSector = mock(SectorAPI.class);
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
