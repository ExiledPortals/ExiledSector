package exiledsector.ui.refit;

public enum RefitPicker {

    WEAPONS("com.fs.starfarer.coreui.refit.WeaponPickerDialog"),
    FIGHTERS("com.fs.starfarer.coreui.refit.FighterPickerDialog");

    private final String dialogClassName;
    private Class<?> dialogClass;

    RefitPicker(String dialogClassName) {
        this.dialogClassName = dialogClassName;
    }

    public String dialogClassName() {
        return dialogClassName;
    }

    public Class<?> dialogClass() throws ClassNotFoundException {
        if (dialogClass == null) {
            dialogClass = Class.forName(dialogClassName, false, RefitPicker.class.getClassLoader());
        }
        return dialogClass;
    }
}
