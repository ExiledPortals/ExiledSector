package exiledsector.compat;

import exiledsector.ui.refit.UiReflection;

import java.util.ArrayList;
import java.util.List;

public final class RefitFiltersCompat {

    public static final String MOD_ID = "refitfilters";
    public static final List<String> TESTED_VERSIONS = List.of("4.0.0");
    public static final String PICKER_CLASS = "com.fs.starfarer.coreui.refit.WeaponPickerDialog";
    public static final String FIGHTER_PICKER_CLASS = "com.fs.starfarer.coreui.refit.FighterPickerDialog";
    public static final String REBUILD_PICKER = "notifyFilterChanged";
    public static final String PLACE_PICKER_VERTICALLY = "updateYPosition";
    public static final String PICKER_INNER_PANEL = "getInnerPanel";
    public static final List<String> PICKER_METHODS = List.of(REBUILD_PICKER, PLACE_PICKER_VERTICALLY, PICKER_INNER_PANEL, "getSlotButton");
    public static final CompatTarget TARGET = new CompatTarget("Refit Filters", List.of(MOD_ID), TESTED_VERSIONS,
            () -> missingPickerMethods(PICKER_CLASS, FIGHTER_PICKER_CLASS));

    private RefitFiltersCompat() {
    }

    static List<String> missingPickerMethods(String... pickerClassNames) {
        List<String> missing = new ArrayList<>();
        for (String pickerClassName : pickerClassNames) {
            missing.addAll(missingMethodsOf(pickerClassName));
        }
        return missing;
    }

    private static List<String> missingMethodsOf(String pickerClassName) {
        Class<?> pickerClass;
        try {
            pickerClass = Class.forName(pickerClassName, false, RefitFiltersCompat.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return List.of(pickerClassName + ", whose list both mods change");
        }
        List<String> missing = new ArrayList<>();
        for (String methodName : PICKER_METHODS) {
            if (!hasNoArgumentMethod(pickerClass, methodName)) {
                missing.add(pickerClassName + "." + methodName + "(), which both mods call to rebuild and place the picker");
            }
        }
        return missing;
    }

    // java:S1181: UiReflection reads methods through method handles that declare Throwable; any failure means the method can't be reached
    @SuppressWarnings("java:S1181")
    private static boolean hasNoArgumentMethod(Class<?> type, String methodName) {
        try {
            return UiReflection.onlyOverloadParameterTypes(type, methodName, 0) != null;
        } catch (Throwable e) {
            return false;
        }
    }
}
