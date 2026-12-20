package exiledsector.ui.atlas;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.wormhole.ColonyFreeAtlas;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@RecordedKitMocks
class AtlasAbilityTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private CampaignUIAPI campaignUI;
    private SettingsAPI settings;
    private CampaignFleetAPI playerFleet;
    private AtlasAbility ability;

    @BeforeEach
    void setUp() {
        settings = game.settings();
        campaignUI = game.campaignUI();
        playerFleet = game.playerFleet();
        ability = new AtlasAbility();
        ability.init(ColonyFreeAtlas.ABILITY_ID, playerFleet);
        game.luna().set(StarChartSettings.NO_COLONY_FIELD_ID, true);
        StarChartSettings.reloadSettings();
    }

    @Test
    void pressingItOpensTheAtlasDialogOnThePlayerFleet() {
        assertTrue(ability.isUsable());

        ability.pressButton();

        verify(campaignUI).showInteractionDialog(any(AtlasAbilityDialog.class), eq(playerFleet));
    }

    @Test
    void itDoesNothingWhileADialogIsOpenOrTheSettingIsOff() {
        when(campaignUI.isShowingDialog()).thenReturn(true);
        assertFalse(ability.isUsable());
        when(campaignUI.isShowingDialog()).thenReturn(false);
        game.luna().set(StarChartSettings.NO_COLONY_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        assertFalse(ability.isUsable());

        ability.pressButton();

        verify(campaignUI, never()).showInteractionDialog(any(), any());
    }

    @Test
    void theAtlasOpensInsideTheAbilityDialogOnItsFirstFrameNotDuringInit() {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class, withSettings().extraInterfaces(UIPanelAPI.class));
        UIPanelAPI dialogPanel = (UIPanelAPI) dialog;
        when(dialog.getOptionPanel()).thenReturn(mock(OptionPanelAPI.class));
        when(dialogPanel.addComponent(any())).thenReturn(mock(PositionAPI.class));
        when(settings.createCustom(anyFloat(), anyFloat(), any())).thenReturn(mock(CustomPanelAPI.class));
        AtlasAbilityDialog plugin = new AtlasAbilityDialog();

        plugin.init(dialog);

        verify(settings, never()).createCustom(anyFloat(), anyFloat(), any());

        plugin.advance(0f);

        verify(dialogPanel).addComponent(any());
    }
}
