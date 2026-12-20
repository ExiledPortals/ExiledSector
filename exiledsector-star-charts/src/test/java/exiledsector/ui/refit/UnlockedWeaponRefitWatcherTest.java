package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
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

class UnlockedWeaponRefitWatcherTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final UnlockedWeaponRefitWatcher watcher = new UnlockedWeaponRefitWatcher();
    private CargoAPI cargo;
    private CargoStackAPI token;

    @BeforeEach
    void putATokenInCargo() {
        cargo = game.cargo();
        token = mock(CargoStackAPI.class);
        when(token.isWeaponStack()).thenReturn(true);
        when(token.getData()).thenReturn(UnlockedWeaponSpecs.specId("aaa"));
        when(cargo.getStacksCopy()).thenReturn(List.of(token));
    }

    private void showTab(CoreUITabId tab) {
        when(game.campaignUI().getCurrentCoreTab()).thenReturn(tab);
        watcher.advance(0.016f);
    }

    @Test
    void leavingTheRefitScreenTakesTokensBackAndForgetsTheChosenList() {
        showTab(CoreUITabId.REFIT);
        UnlockedWeaponPickerMode.choose(true);

        showTab(CoreUITabId.FLEET);

        verify(cargo).removeStack(token);
        assertFalse(UnlockedWeaponPickerMode.unlockedChosen());
    }

    @Test
    void theChosenListStaysWhileTheRefitScreenIsOpen() {
        showTab(CoreUITabId.REFIT);
        UnlockedWeaponPickerMode.choose(true);

        showTab(CoreUITabId.REFIT);

        assertTrue(UnlockedWeaponPickerMode.unlockedChosen());
        verify(cargo, never()).removeStack(token);
    }

    @Test
    void outsideTheRefitScreenCargoIsLeftAlone() {
        showTab(CoreUITabId.CARGO);

        verify(cargo, never()).removeStack(token);
    }

    @Test
    void theWatcherIsRegisteredOncePerSector() {
        when(game.sector().hasTransientScript(UnlockedWeaponRefitWatcher.class)).thenReturn(false, true);

        UnlockedWeaponRefitWatcher.register(game.sector());
        UnlockedWeaponRefitWatcher.register(game.sector());

        verify(game.sector()).addTransientScript(any(UnlockedWeaponRefitWatcher.class));
    }
}
