package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemStore;
import exiledsector.items.unlocked.UnlockedItemCustody;
import exiledsector.items.unlocked.UnlockedItemLoan;

import java.util.List;

public final class UnlockedRefitWatcher implements EveryFrameScript {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedRefitWatcher.class,
            ExiledSector.LOG_PREFIX + "The refit pickers' DRM-unlocked lists are off until the game restarts; mounted unlocked weapons and LPCs keep working");
    static final float SHIP_DISPLAY_CHECK_SECONDS = 1f;
    private static final List<PickerKind<?>> PICKER_KINDS = List.of(WeaponPickerKind.INSTANCE, FighterPickerKind.INSTANCE);

    private final IntervalUtil shipDisplayCheck = new IntervalUtil(SHIP_DISPLAY_CHECK_SECONDS, SHIP_DISPLAY_CHECK_SECONDS);
    private boolean inRefit;
    private Object dialogParent;
    private Object trackedPicker;
    private PickerKind<?> trackedKind;
    private UnlockedPickerTabs trackedTabs;
    private UnlockedWeaponSlotRings slotRings;

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(UnlockedRefitWatcher.class)) {
            sector.addTransientScript(new UnlockedRefitWatcher());
        }
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    @Override
    public void advance(float amount) {
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        boolean refitShowing = campaignUI != null && campaignUI.getCurrentCoreTab() == CoreUITabId.REFIT;
        if (!refitShowing) {
            if (inRefit) {
                leaveRefit();
            }
            return;
        }
        if (!inRefit) {
            enterRefit(campaignUI);
        }
        shipDisplayCheck.advance(amount);
        if (shipDisplayCheck.intervalElapsed()) {
            attachSlotRings();
        }
        watchPicker();
    }

    static boolean featureOn(PickerKind<?> kind) {
        return pickerWorking(kind) && kind.familyOn();
    }

    static boolean pickerWorking(PickerKind<?> kind) {
        return !GUARD.failed() && !kind.guard().failed();
    }

    // java:S1181: the refit screen is reached by reflection; any failure turns the unlocked list off instead of breaking the screen
    @SuppressWarnings("java:S1181")
    private void enterRefit(CampaignUIAPI campaignUI) {
        inRefit = true;
        UnlockedPickerMode.forget();
        try {
            Object coreUi = UiReflection.coreUI(campaignUI);
            Object subDialogParent = UiReflection.call(coreUi, "getDialogParentForSubDialog");
            dialogParent = subDialogParent != null ? subDialogParent : coreUi;
        } catch (Throwable e) {
            GUARD.disable(e);
        }
        attachSlotRings();
    }

    private void leaveRefit() {
        inRefit = false;
        dialogParent = null;
        pickerClosed();
        slotRings = null;
        UnlockedPickerMode.forget();
        UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
    }

    private void attachSlotRings() {
        slotRings = UnlockedWeaponSlotRings.attachToCurrentShipDisplay(slotRings);
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the unlocked list off instead of breaking the screen
    @SuppressWarnings("java:S1181")
    private void watchPicker() {
        if (dialogParent == null) return;
        try {
            OpenPicker openPicker = findPicker();
            if ((openPicker == null ? null : openPicker.panel()) == trackedPicker) return;
            if (trackedPicker != null) {
                pickerClosed();
            }
            if (openPicker != null) {
                pickerOpened(openPicker);
            }
        } catch (Throwable e) {
            if (trackedTabs != null) {
                trackedTabs.fail(e);
            } else {
                (trackedKind != null ? trackedKind.guard() : GUARD).disable(e);
                takeBackTokens();
            }
        }
    }

    private OpenPicker findPicker() throws Throwable {
        for (Object child : UiReflection.children(dialogParent)) {
            for (PickerKind<?> kind : PICKER_KINDS) {
                if (isPickerOf(kind, child)) {
                    return new OpenPicker(child, kind);
                }
            }
        }
        return null;
    }

    private static boolean isPickerOf(PickerKind<?> kind, Object child) {
        if (kind.guard().failed()) return false;
        try {
            return kind.pickerClass().isInstance(child);
        } catch (ClassNotFoundException e) {
            kind.guard().disable(e);
            return false;
        }
    }

    private void pickerClosed() {
        trackedPicker = null;
        trackedKind = null;
        trackedTabs = null;
        takeBackTokens();
        if (slotRings != null) {
            slotRings.invalidate();
        }
    }

    private void pickerOpened(OpenPicker openPicker) throws Throwable {
        trackedPicker = openPicker.panel();
        PickerKind<?> kind = openPicker.kind();
        trackedKind = kind;
        if (!(openPicker.panel() instanceof UIPanelAPI dialog)) {
            throw new IllegalStateException("The refit picker is not a panel");
        }
        if (takeBackTokens() > 0 && pickerWorking(kind)) {
            new UnlockedPicker(kind, dialog).rebuild();
        }
        if (featureOn(kind)) {
            trackedTabs = UnlockedPickerTabs.attach(kind, dialog);
        }
    }

    private record OpenPicker(Object panel, PickerKind<?> kind) {
    }

    private static int takeBackTokens() {
        CargoAPI cargo = PlayerFleet.cargoOrNull();
        return cargo == null ? 0 : UnlockedItemLoan.takeBack(cargo);
    }
}
