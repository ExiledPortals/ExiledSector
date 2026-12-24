package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.ui.refit.InjectionGuard;
import exiledsector.ui.refit.PickerList;
import exiledsector.ui.refit.UiReflection;

import static exiledsector.ui.refit.UiReflection.call;

public final class PickerFilters implements EveryFrameScript {

    static final InjectionGuard GUARD = new InjectionGuard(PickerFilters.class,
            ExiledSector.LOG_PREFIX + "The refit pickers' filters are off until the game restarts");

    private static final PickerType[] PICKER_TYPES = PickerType.values();

    private static FilterSession openSession;

    private boolean inRefit;
    private boolean filtersOn;
    private Object dialogParent;

    private PickerFilters() {
    }

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(PickerFilters.class)) {
            sector.addTransientScript(new PickerFilters());
        }
    }

    // java:S1181: a filter failure turns the filters off and leaves the plain vanilla rebuild to the caller
    @SuppressWarnings("java:S1181")
    public static void rebuild(UIPanelAPI dialog) throws Throwable {
        FilterSession session = openSession;
        if (session != null && session.dialog() == dialog && !GUARD.failed()) {
            try {
                session.rebuild();
                return;
            } catch (Throwable e) {
                GUARD.disable(e);
                closeSession();
            }
        }
        call(dialog, PickerList.REBUILD_PICKER);
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    // java:S1181: the pickers are vanilla panels reached by reflection; any failure turns the filters off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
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
        if (GUARD.failed()) {
            restoreVanillaPicker();
            return;
        }
        try {
            if (!inRefit) {
                enterRefit(campaignUI);
            }
            if (filtersOn) {
                watchPicker();
            }
        } catch (Throwable e) {
            GUARD.disable(e);
            restoreVanillaPicker();
        }
    }

    // java:S1181: the vanilla rebuild is reached by reflection; when it fails too, the picker stays as it was until it closes
    @SuppressWarnings("java:S1181")
    private static void restoreVanillaPicker() {
        FilterSession session = openSession;
        closeSession();
        if (session == null) {
            return;
        }
        try {
            call(session.dialog(), PickerList.REBUILD_PICKER);
        } catch (Throwable e) {
            GUARD.disable(e);
        }
    }

    private void enterRefit(CampaignUIAPI campaignUI) throws Throwable {
        inRefit = true;
        filtersOn = PickerFilterSettings.enabled();
        Object coreUi = UiReflection.coreUI(campaignUI);
        Object subDialogParent = call(coreUi, "getDialogParentForSubDialog");
        dialogParent = subDialogParent != null ? subDialogParent : coreUi;
    }

    private void leaveRefit() {
        inRefit = false;
        dialogParent = null;
        closeSession();
    }

    private void watchPicker() throws Throwable {
        UIPanelAPI openPicker = null;
        PickerType openType = null;
        for (Object child : UiReflection.children(dialogParent)) {
            for (PickerType pickerType : PICKER_TYPES) {
                if (pickerType.pickerClass().isInstance(child) && child instanceof UIPanelAPI pickerPanel) {
                    openPicker = pickerPanel;
                    openType = pickerType;
                }
            }
        }
        if (openSession != null && openSession.dialog() != openPicker) {
            closeSession();
        }
        if (openPicker == null) {
            return;
        }
        if (openSession == null) {
            openSession = new FilterSession(openType, openPicker);
        }
        openSession.advance();
    }

    private static void closeSession() {
        if (openSession != null) {
            openSession.close();
            openSession = null;
        }
    }
}
