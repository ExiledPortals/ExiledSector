package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public final class RefitPickerWatch implements EveryFrameScript {

    private static final RefitPicker[] PICKERS = RefitPicker.values();

    private final List<Listener> listeners = new ArrayList<>();
    private final Set<RefitPicker> unloadablePickers = EnumSet.noneOf(RefitPicker.class);
    private boolean inRefit;
    private Object dialogParent;
    private boolean pickerScanned;
    private OpenPicker scannedPicker;
    private Throwable scanFailure;

    public interface Listener {

        void refitEntered();

        void refitUnreachable(Throwable failure);

        void refitFrame(float amount, RefitPickerWatch watch);

        void refitLeft();
    }

    public record OpenPicker(RefitPicker picker, UIPanelAPI dialog) {
    }

    RefitPickerWatch() {
    }

    public static void listen(SectorAPI sector, Class<? extends Listener> listenerClass, Supplier<? extends Listener> listener) {
        RefitPickerWatch watch = watchIn(sector);
        if (watch == null) {
            watch = new RefitPickerWatch();
            sector.addTransientScript(watch);
        }
        watch.listen(listenerClass, listener);
    }

    private static RefitPickerWatch watchIn(SectorAPI sector) {
        for (EveryFrameScript script : sector.getTransientScripts()) {
            if (script instanceof RefitPickerWatch watch) {
                return watch;
            }
        }
        return null;
    }

    void listen(Class<? extends Listener> listenerClass, Supplier<? extends Listener> listener) {
        for (Listener existing : listeners) {
            if (listenerClass.isInstance(existing)) {
                return;
            }
        }
        listeners.add(listener.get());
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
        if (!RefitScreen.showing(campaignUI)) {
            if (inRefit) {
                leaveRefit();
            }
            return;
        }
        boolean entering = !inRefit;
        Throwable reachFailure = entering ? enterRefit(campaignUI) : null;
        pickerScanned = false;
        for (int index = 0; index < listeners.size(); index++) {
            Listener listener = listeners.get(index);
            if (entering) {
                listener.refitEntered();
            }
            if (reachFailure != null) {
                listener.refitUnreachable(reachFailure);
            }
            listener.refitFrame(amount, this);
        }
    }

    public OpenPicker openPicker() throws Throwable {
        if (!pickerScanned) {
            pickerScanned = true;
            scan();
        }
        if (scanFailure != null) {
            throw scanFailure;
        }
        return scannedPicker;
    }

    public boolean loads(RefitPicker picker) {
        return !unloadablePickers.contains(picker);
    }

    // java:S1181: the refit screen is reached by reflection; any failure is handed to each listener, which decides what to turn off
    @SuppressWarnings("java:S1181")
    private Throwable enterRefit(CampaignUIAPI campaignUI) {
        inRefit = true;
        try {
            dialogParent = RefitScreen.dialogParent(campaignUI);
            return null;
        } catch (Throwable e) {
            dialogParent = null;
            return e;
        }
    }

    private void leaveRefit() {
        inRefit = false;
        dialogParent = null;
        scannedPicker = null;
        scanFailure = null;
        for (int index = 0; index < listeners.size(); index++) {
            listeners.get(index).refitLeft();
        }
    }

    // java:S1181: the dialog's children are read by reflection; the failure is handed to each listener that asks this frame
    @SuppressWarnings("java:S1181")
    private void scan() {
        OpenPicker previousPicker = scannedPicker;
        scannedPicker = null;
        scanFailure = null;
        if (dialogParent == null) {
            return;
        }
        try {
            scannedPicker = findOpenPicker(previousPicker);
        } catch (Throwable e) {
            scanFailure = e;
        }
    }

    private OpenPicker findOpenPicker(OpenPicker previousPicker) throws Throwable {
        for (Object child : UiReflection.children(dialogParent)) {
            if (child instanceof UIPanelAPI dialog) {
                for (RefitPicker picker : PICKERS) {
                    if (isShowing(picker, child)) {
                        boolean stillOpen = previousPicker != null && previousPicker.dialog() == dialog;
                        return stillOpen ? previousPicker : new OpenPicker(picker, dialog);
                    }
                }
            }
        }
        return null;
    }

    private boolean isShowing(RefitPicker picker, Object child) throws ClassNotFoundException {
        if (unloadablePickers.contains(picker)) {
            return false;
        }
        try {
            return picker.dialogClass().isInstance(child);
        } catch (ClassNotFoundException | LinkageError e) {
            unloadablePickers.add(picker);
            throw e;
        }
    }
}
