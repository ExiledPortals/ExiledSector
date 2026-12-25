package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

@RecordedKitMocks
class UnlockedRefitWatcherTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final RefitPickerWatch watch = new RefitPickerWatch();
    private CargoAPI cargo;
    private CargoStackAPI token;

    @BeforeEach
    void putATokenInCargo() {
        watch.listen(UnlockedRefitWatcher.class, UnlockedRefitWatcher::new);
        cargo = game.cargo();
        token = mock(CargoStackAPI.class);
        when(token.isWeaponStack()).thenReturn(true);
        when(token.getData()).thenReturn(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        when(cargo.getStacksCopy()).thenReturn(List.of(token));
    }

    private void showTab(CoreUITabId tab) {
        when(game.campaignUI().getCurrentCoreTab()).thenReturn(tab);
        watch.advance(0.016f);
    }

    @Test
    void aFighterPickerFailureLeavesTheWeaponPickerWorking() {
        FighterPickerKind.INSTANCE.guard().disable(new IllegalStateException("fighter picker layout changed"));

        assertTrue(UnlockedRefitWatcher.pickerWorking(WeaponPickerKind.INSTANCE));
        assertFalse(UnlockedRefitWatcher.pickerWorking(FighterPickerKind.INSTANCE));
    }

    private void showRefitWithAPanelOpen() {
        RefitPickerWatchTest.Core core = new RefitPickerWatchTest.Core();
        core.children.add(mock(UIPanelAPI.class));
        RefitPickerWatchTest.CampaignState campaignState = mock(RefitPickerWatchTest.CampaignState.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));
        campaignState.core = core;
        doReturn(null).when(campaignState).getCurrentInteractionDialog();
        doReturn(CoreUITabId.REFIT).when(campaignState).getCurrentCoreTab();
        when(game.sector().getCampaignUI()).thenReturn(campaignState);
    }

    @Test
    void aPickerClassThatFailsToLoadTurnsOffOnlyThatPickersList() {
        showRefitWithAPanelOpen();

        watch.advance(0.016f);

        assertFalse(UnlockedRefitWatcher.pickerWorking(WeaponPickerKind.INSTANCE));
        assertTrue(UnlockedRefitWatcher.pickerWorking(FighterPickerKind.INSTANCE));
    }

    @Test
    void aPickerClassThatFailedToLoadIsNotRetriedAfterASaveLoads() {
        showRefitWithAPanelOpen();
        watch.advance(0.016f);
        RefitPickerWatch afterLoad = new RefitPickerWatch();
        afterLoad.listen(UnlockedRefitWatcher.class, UnlockedRefitWatcher::new);

        afterLoad.advance(0.016f);

        assertFalse(UnlockedRefitWatcher.GUARD.failed());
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
    void theWatcherListensOncePerSector() {
        List<EveryFrameScript> transientScripts = new ArrayList<>();
        when(game.sector().getTransientScripts()).thenReturn(transientScripts);
        doAnswer(invocation -> transientScripts.add(invocation.getArgument(0))).when(game.sector()).addTransientScript(any());

        UnlockedRefitWatcher.register(game.sector());
        UnlockedRefitWatcher.register(game.sector());
        RefitPickerWatch registeredWatch = (RefitPickerWatch) transientScripts.get(0);
        when(game.campaignUI().getCurrentCoreTab()).thenReturn(CoreUITabId.REFIT);
        registeredWatch.advance(0.016f);
        when(game.campaignUI().getCurrentCoreTab()).thenReturn(CoreUITabId.FLEET);
        registeredWatch.advance(0.016f);

        verify(game.sector()).addTransientScript(any(RefitPickerWatch.class));
        verify(cargo).removeStack(token);
    }
}
