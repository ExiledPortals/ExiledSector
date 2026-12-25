package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class UnlockedRefitWatcherTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final UnlockedRefitWatcher watcher = new UnlockedRefitWatcher();
    private CargoAPI cargo;
    private CargoStackAPI token;

    @BeforeEach
    void putATokenInCargo() {
        cargo = game.cargo();
        token = mock(CargoStackAPI.class);
        when(token.isWeaponStack()).thenReturn(true);
        when(token.getData()).thenReturn(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        when(cargo.getStacksCopy()).thenReturn(List.of(token));
    }

    private void showTab(CoreUITabId tab) {
        when(game.campaignUI().getCurrentCoreTab()).thenReturn(tab);
        watcher.advance(0.016f);
    }

    @Test
    void aFighterPickerFailureLeavesTheWeaponPickerWorking() {
        FighterPickerKind.INSTANCE.guard().disable(new IllegalStateException("fighter picker layout changed"));

        assertTrue(UnlockedRefitWatcher.pickerWorking(WeaponPickerKind.INSTANCE));
        assertFalse(UnlockedRefitWatcher.pickerWorking(FighterPickerKind.INSTANCE));
    }

    @Test
    void leavingTheRefitScreenTakesTokensBackAndForgetsTheChosenList() {
        showTab(CoreUITabId.REFIT);
        UnlockedPickerMode.choose(true);

        showTab(CoreUITabId.FLEET);

        verify(cargo).removeStack(token);
        assertFalse(UnlockedPickerMode.unlockedChosen());
    }

    @Test
    void theChosenListStaysWhileTheRefitScreenIsOpen() {
        showTab(CoreUITabId.REFIT);
        UnlockedPickerMode.choose(true);

        showTab(CoreUITabId.REFIT);

        assertTrue(UnlockedPickerMode.unlockedChosen());
        verify(cargo, never()).removeStack(token);
    }

    @Test
    void outsideTheRefitScreenCargoIsLeftAlone() {
        showTab(CoreUITabId.CARGO);

        verify(cargo, never()).removeStack(token);
    }

    @Test
    void theWatcherIsRegisteredOncePerSector() {
        when(game.sector().hasTransientScript(UnlockedRefitWatcher.class)).thenReturn(false, true);

        UnlockedRefitWatcher.register(game.sector());
        UnlockedRefitWatcher.register(game.sector());

        verify(game.sector()).addTransientScript(any(UnlockedRefitWatcher.class));
    }
}
