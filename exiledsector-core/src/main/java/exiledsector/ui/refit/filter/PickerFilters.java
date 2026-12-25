package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ExiledSector;
import exiledsector.ui.refit.InjectionGuard;
import exiledsector.ui.refit.PickerList;
import exiledsector.ui.refit.RefitPickerWatch;

import static exiledsector.ui.refit.UiReflection.call;

public final class PickerFilters implements RefitPickerWatch.Listener {

    static final InjectionGuard GUARD = new InjectionGuard(PickerFilters.class,
            ExiledSector.LOG_PREFIX + "The refit pickers' filters are off until the game restarts");

    private static FilterSession openSession;

    private boolean filtersOn;

    private PickerFilters() {
    }

    public static void register(SectorAPI sector) {
        RefitPickerWatch.listen(sector, PickerFilters.class, PickerFilters::new);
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
    public void refitEntered() {
        filtersOn = PickerFilterSettings.enabled();
    }

    @Override
    public void refitUnreachable(Throwable failure) {
        if (!GUARD.failed()) {
            GUARD.disable(failure);
        }
        restoreVanillaPicker();
    }

    // java:S1181: the pickers are vanilla panels reached by reflection; any failure turns the filters off instead of breaking the refit screen
    @SuppressWarnings("java:S1181")
    @Override
    public void refitFrame(float amount, RefitPickerWatch watch) {
        if (GUARD.failed()) {
            restoreVanillaPicker();
            return;
        }
        try {
            if (filtersOn) {
                watchPicker(watch.openPicker());
            }
        } catch (Throwable e) {
            GUARD.disable(e);
            restoreVanillaPicker();
        }
    }

    @Override
    public void refitLeft() {
        closeSession();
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

    private static void watchPicker(RefitPickerWatch.OpenPicker openPicker) throws Throwable {
        UIPanelAPI openDialog = openPicker == null ? null : openPicker.dialog();
        if (openSession != null && openSession.dialog() != openDialog) {
            closeSession();
        }
        if (openPicker == null) {
            return;
        }
        if (openSession == null) {
            openSession = new FilterSession(PickerType.of(openPicker.picker()), openDialog);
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
