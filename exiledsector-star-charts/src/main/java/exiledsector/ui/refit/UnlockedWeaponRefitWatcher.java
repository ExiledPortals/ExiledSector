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
import exiledsector.items.ItemType;
import exiledsector.items.weapon.UnlockedWeaponCustody;
import exiledsector.items.weapon.UnlockedWeaponLoan;
import exiledsector.items.weapon.UnlockedWeaponSpecs;

public final class UnlockedWeaponRefitWatcher implements EveryFrameScript {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedWeaponRefitWatcher.class,
            "[ExiledSector] The refit weapon picker's DRM-unlocked list is off until the game restarts; mounted unlocked weapons keep working");
    static final float SHIP_DISPLAY_CHECK_SECONDS = 1f;

    private final IntervalUtil shipDisplayCheck = new IntervalUtil(SHIP_DISPLAY_CHECK_SECONDS, SHIP_DISPLAY_CHECK_SECONDS);
    private boolean inRefit;
    private Object dialogParent;
    private Object trackedPicker;
    private UnlockedWeaponPickerTabs trackedTabs;
    private UnlockedWeaponSlotRings slotRings;

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(UnlockedWeaponRefitWatcher.class)) {
            sector.addTransientScript(new UnlockedWeaponRefitWatcher());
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

    static boolean familyOn() {
        return UnlockedWeaponSpecs.available() && ExiledSector.domainEnabledFor(ItemType.WEAPON);
    }

    static boolean featureOn() {
        return !GUARD.failed() && familyOn();
    }

    // java:S1181: the refit screen is reached by reflection; any failure turns the unlocked list off instead of breaking the screen
    @SuppressWarnings("java:S1181")
    private void enterRefit(CampaignUIAPI campaignUI) {
        inRefit = true;
        UnlockedWeaponPickerMode.forget();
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
        trackedPicker = null;
        trackedTabs = null;
        slotRings = null;
        UnlockedWeaponPickerMode.forget();
        takeBackTokens();
        UnlockedWeaponCustody.noteFleetMounts(PlayerFleet.members(), ItemStore.get());
    }

    private void attachSlotRings() {
        slotRings = UnlockedWeaponSlotRings.attachToCurrentShipDisplay(slotRings);
    }

    // java:S1181: the picker is a vanilla panel reached by reflection; any failure turns the unlocked list off instead of breaking the screen
    @SuppressWarnings("java:S1181")
    private void watchPicker() {
        if (dialogParent == null) return;
        try {
            Object openPicker = findPicker();
            if (openPicker == trackedPicker) return;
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
                GUARD.disable(e);
                takeBackTokens();
            }
        }
    }

    private Object findPicker() throws Throwable {
        Class<?> pickerClass = UnlockedWeaponPicker.pickerClass();
        for (Object child : UiReflection.children(dialogParent)) {
            if (pickerClass.isInstance(child)) {
                return child;
            }
        }
        return null;
    }

    private void pickerClosed() {
        trackedPicker = null;
        trackedTabs = null;
        takeBackTokens();
        if (slotRings != null) {
            slotRings.invalidate();
        }
    }

    private void pickerOpened(Object openPicker) throws Throwable {
        trackedPicker = openPicker;
        if (!(openPicker instanceof UIPanelAPI dialog)) {
            throw new IllegalStateException("The weapon picker is not a panel");
        }
        if (takeBackTokens() > 0 && !GUARD.failed()) {
            new UnlockedWeaponPicker(dialog).rebuild();
        }
        if (featureOn()) {
            trackedTabs = UnlockedWeaponPickerTabs.attach(dialog);
        }
    }

    private static int takeBackTokens() {
        CargoAPI cargo = PlayerFleet.cargoOrNull();
        return cargo == null ? 0 : UnlockedWeaponLoan.takeBack(cargo);
    }
}
