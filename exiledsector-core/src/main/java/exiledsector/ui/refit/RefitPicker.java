package exiledsector.ui.refit;

import java.util.EnumSet;
import java.util.Set;

public enum RefitPicker {

    WEAPONS("com.fs.starfarer.coreui.refit.WeaponPickerDialog"),
    FIGHTERS("com.fs.starfarer.coreui.refit.FighterPickerDialog");

    private static final Set<RefitPicker> UNLOADABLE = EnumSet.noneOf(RefitPicker.class);

    private final String dialogClassName;
    private Class<?> dialogClass;

    RefitPicker(String dialogClassName) {
        this.dialogClassName = dialogClassName;
    }

    public String dialogClassName() {
        return dialogClassName;
    }

    public boolean loads() {
        return !UNLOADABLE.contains(this);
    }

    void markUnloadable() {
        UNLOADABLE.add(this);
    }

    public Class<?> dialogClass() throws ClassNotFoundException {
        if (dialogClass == null) {
            dialogClass = Class.forName(dialogClassName, false, RefitPicker.class.getClassLoader());
        }
        return dialogClass;
    }
}
