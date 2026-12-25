package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.IntervalUtil;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.items.ItemStore;
import exiledsector.items.unlocked.UnlockedItemCustody;
import exiledsector.items.unlocked.UnlockedItemLoan;

import java.util.List;

public final class UnlockedRefitWatcher implements RefitPickerWatch.Listener {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedRefitWatcher.class,
            ExiledSector.LOG_PREFIX + "The refit pickers' DRM-unlocked lists are off until the game restarts; mounted unlocked weapons and LPCs keep working");
    static final float SHIP_DISPLAY_CHECK_SECONDS = 1f;
    private static final List<PickerKind<?>> PICKER_KINDS = List.of(WeaponPickerKind.INSTANCE, FighterPickerKind.INSTANCE);

    private final IntervalUtil shipDisplayCheck = new IntervalUtil(SHIP_DISPLAY_CHECK_SECONDS, SHIP_DISPLAY_CHECK_SECONDS);
    private UIPanelAPI trackedPicker;
    private PickerKind<?> trackedKind;
    private UnlockedPickerTabs trackedTabs;
    private UnlockedWeaponSlotRings slotRings;

    public static void register(SectorAPI sector) {
        RefitPickerWatch.listen(sector, UnlockedRefitWatcher.class, UnlockedRefitWatcher::new);
    }

    @Override
    public void refitEntered() {
        UnlockedPickerMode.forget();
        attachSlotRings();
    }

    @Override
    public void refitUnreachable(Throwable failure) {
        GUARD.disable(failure);
    }

    @Override
    public void refitFrame(float amount, RefitPickerWatch watch) {
        shipDisplayCheck.advance(amount);
        if (shipDisplayCheck.intervalElapsed()) {
            attachSlotRings();
        }
        watchPicker(watch);
    }

    @Override
    public void refitLeft() {
        pickerClosed();
        slotRings = null;
        UnlockedPickerMode.forget();
        UnlockedItemCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
    }

    static boolean featureOn(PickerKind<?> kind) {
        return pickerWorking(kind) && kind.familyOn();
    }

    static boolean pickerWorking(PickerKind<?> kind) {
        return !GUARD.failed() && !kind.guard().failed();
    }

    private void attachSlotRings() {
        slotRings = UnlockedWeaponSlotRings.attachToCurrentShipDisplay(slotRings);
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the unlocked list off instead of breaking the screen
    @SuppressWarnings("java:S1181")
    private void watchPicker(RefitPickerWatch watch) {
        try {
            RefitPickerWatch.OpenPicker openPicker = watch.openPicker();
            PickerKind<?> openKind = openPicker == null ? null : kindOf(openPicker.picker());
            UIPanelAPI openDialog = openKind == null || openKind.guard().failed() ? null : openPicker.dialog();
            if (openDialog == trackedPicker) return;
            if (trackedPicker != null) {
                pickerClosed();
            }
            if (openDialog != null) {
                pickerOpened(openDialog, openKind);
            }
        } catch (Throwable e) {
            PickerKind<?> unloadableKind = newlyUnloadableKind(watch);
            if (unloadableKind != null) {
                unloadableKind.guard().disable(e);
            } else if (trackedTabs != null) {
                trackedTabs.fail(e);
            } else {
                (trackedKind != null ? trackedKind.guard() : GUARD).disable(e);
                takeBackTokens();
            }
        }
    }

    private static PickerKind<?> newlyUnloadableKind(RefitPickerWatch watch) {
        for (int index = 0; index < PICKER_KINDS.size(); index++) {
            PickerKind<?> kind = PICKER_KINDS.get(index);
            if (!kind.guard().failed() && !watch.loads(kind.picker())) {
                return kind;
            }
        }
        return null;
    }

    private static PickerKind<?> kindOf(RefitPicker picker) {
        for (int index = 0; index < PICKER_KINDS.size(); index++) {
            PickerKind<?> kind = PICKER_KINDS.get(index);
            if (kind.picker() == picker) {
                return kind;
            }
        }
        return null;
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

    private void pickerOpened(UIPanelAPI dialog, PickerKind<?> kind) throws Throwable {
        trackedPicker = dialog;
        trackedKind = kind;
        if (takeBackTokens() > 0 && pickerWorking(kind)) {
            new UnlockedPicker(kind, dialog).rebuild();
        }
        if (featureOn(kind)) {
            trackedTabs = UnlockedPickerTabs.attach(kind, dialog);
        }
    }

    private static int takeBackTokens() {
        CargoAPI cargo = PlayerFleet.cargoOrNull();
        return cargo == null ? 0 : UnlockedItemLoan.takeBack(cargo);
    }
}
