package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.compat.RefitFiltersCompat;

import java.util.List;

import static exiledsector.ui.refit.UiReflection.call;

final class UnlockedWeaponPicker {

    static final String REBUILD = "notifyFilterChanged";
    static final String PLACE_VERTICALLY = "updateYPosition";
    static final String INNER_PANEL = "getInnerPanel";
    private static final String LIST_MARKER = "collapseEmptySlots";
    private static final String ROW_CONTENT_MARKER = "getInfo";

    private static Class<?> pickerClass;

    private final UIPanelAPI dialog;

    UnlockedWeaponPicker(UIPanelAPI dialog) {
        this.dialog = dialog;
    }

    static Class<?> pickerClass() throws ClassNotFoundException {
        if (pickerClass == null) {
            pickerClass = Class.forName(RefitFiltersCompat.PICKER_CLASS, false, UnlockedWeaponPicker.class.getClassLoader());
        }
        return pickerClass;
    }

    UIPanelAPI dialog() {
        return dialog;
    }

    WeaponSlotAPI slot() throws Throwable {
        return UiReflection.fieldOfType(dialog, WeaponSlotAPI.class);
    }

    void rebuild() throws Throwable {
        call(dialog, REBUILD);
    }

    Object list() throws Throwable {
        return UiReflection.childWithMethod(call(dialog, INNER_PANEL), LIST_MARKER, 0);
    }

    static List<?> rows(Object list) throws Throwable {
        return call(list, "getItems") instanceof List<?> rows ? rows : List.of();
    }

    static UIPanelAPI contentOf(Object row) throws Throwable {
        for (Object value : UiReflection.fieldValuesWithMethod(call(row, "getRenderer"), ROW_CONTENT_MARKER, 0)) {
            if (value instanceof UIPanelAPI content) {
                return content;
            }
        }
        return null;
    }

    static WeaponSpecAPI specOf(Object row) throws Throwable {
        return call(contentOf(row), ROW_CONTENT_MARKER) instanceof AutofitPlugin.AvailableWeapon available ? available.getSpec() : null;
    }

    void pruneToUnlocked(Object list) throws Throwable {
        List<?> rows = rows(list);
        List<Object> removedRows = UnlockedWeaponPickerRows.rowsToRemove(rows, UnlockedWeaponPicker::weaponIdOf);
        if (removedRows.isEmpty()) {
            return;
        }
        for (Object row : removedRows) {
            call(list, "removeItem", row);
        }
        call(list, rows.isEmpty() ? "clear" : LIST_MARKER);
        shrinkTo(list, rows.size());
    }

    private void shrinkTo(Object list, int remainingRows) throws Throwable {
        if (!(list instanceof UIComponentAPI listComponent)) {
            return;
        }
        float itemHeight = ((Number) call(list, "getItemHeight")).floatValue();
        float itemPad = ((Number) call(list, "getItemPad")).floatValue();
        PositionAPI listPosition = listComponent.getPosition();
        float builtListHeight = listPosition.getHeight();
        int visibleRows = UnlockedWeaponPickerRows.visibleRows(remainingRows, builtListHeight, itemHeight, itemPad);
        float shrink = builtListHeight - UnlockedWeaponPickerRows.listHeight(visibleRows, itemHeight, itemPad);
        if (shrink <= 0f) {
            return;
        }
        listPosition.setSize(listPosition.getWidth(), builtListHeight - shrink);
        PositionAPI dialogPosition = dialog.getPosition();
        float dialogHeight = dialogPosition.getHeight();
        if (!UiReflection.replaceFirstDeclaredFloat(dialog, pickerClass(), dialogHeight, dialogHeight - shrink)) {
            throw new IllegalStateException("The weapon picker's height field was not found");
        }
        call(dialog, "setSize", dialogPosition.getWidth(), dialogHeight - shrink);
        call(dialog, PLACE_VERTICALLY);
    }

    // java:S1181: UiReflection calls declare Throwable; a row that can't be read stops the pruning, which turns the toggle off
    @SuppressWarnings("java:S1181")
    private static String weaponIdOf(Object row) {
        try {
            WeaponSpecAPI spec = specOf(row);
            return spec == null ? null : spec.getWeaponId();
        } catch (Throwable e) {
            throw new IllegalStateException("Could not read a weapon picker row", e);
        }
    }
}
