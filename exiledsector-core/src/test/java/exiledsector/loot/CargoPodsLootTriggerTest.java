package exiledsector.loot;

import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class CargoPodsLootTriggerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static InteractionDialogAPI dialogWith(String customEntityType) {
        CustomCampaignEntityAPI target = mock(CustomCampaignEntityAPI.class);
        when(target.getCustomEntityType()).thenReturn(customEntityType);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(target);
        return dialog;
    }

    @Test
    void openingCargoPodsWatchesForTheDialogToCloseSoPickedUpItemsReachStorage() {
        new CargoPodsLootTrigger().reportShownInteractionDialog(dialogWith(Entities.CARGO_PODS));

        verify(game.sector()).addTransientScript(any(LootScreenTrigger.ClosingWatch.class));
    }

    @Test
    void otherDialogsAreLeftAlone() {
        new CargoPodsLootTrigger().reportShownInteractionDialog(dialogWith("derelict_probe"));

        verify(game.sector(), never()).addTransientScript(any());
    }
}
