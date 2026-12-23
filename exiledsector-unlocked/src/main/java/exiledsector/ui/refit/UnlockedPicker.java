package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ui.refit.filter.PickerFilters;

import java.util.List;

final class UnlockedPicker {

    private final PickerKind<?> kind;
    private final UIPanelAPI dialog;

    UnlockedPicker(PickerKind<?> kind, UIPanelAPI dialog) {
        this.kind = kind;
        this.dialog = dialog;
    }

    PickerKind<?> kind() {
        return kind;
    }

    UIPanelAPI dialog() {
        return dialog;
    }

    void rebuild() throws Throwable {
        PickerFilters.rebuild(dialog);
    }

    Object list() throws Throwable {
        return PickerList.of(dialog);
    }

    static List<?> rows(Object list) throws Throwable {
        return PickerList.rows(list);
    }

    void pruneToUnlocked(Object list) throws Throwable {
        List<Object> removedRows = UnlockedPickerRows.rowsToRemove(rows(list), this::specIdOf, kind::isUnlockedId);
        PickerList.removeRows(dialog, kind.pickerClass(), list, removedRows);
    }

    // java:S1181: UiReflection calls declare Throwable; a row that can't be read stops the pruning, which turns the toggle off
    @SuppressWarnings("java:S1181")
    String specIdOf(Object row) {
        try {
            return kind.specIdOf(row);
        } catch (Throwable e) {
            throw new IllegalStateException("Could not read a picker row", e);
        }
    }
}
