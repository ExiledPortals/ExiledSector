package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;

import java.util.List;

import static exiledsector.ui.refit.UiReflection.call;

final class UnlockedPicker {

    static final String REBUILD = "notifyFilterChanged";
    static final String PLACE_VERTICALLY = "updateYPosition";
    static final String INNER_PANEL = "getInnerPanel";
    private static final String LIST_MARKER = "collapseEmptySlots";

    private final PickerKind kind;
    private final UIPanelAPI dialog;

    UnlockedPicker(PickerKind kind, UIPanelAPI dialog) {
        this.kind = kind;
        this.dialog = dialog;
    }

    PickerKind kind() {
        return kind;
    }

    UIPanelAPI dialog() {
        return dialog;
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

    void pruneToUnlocked(Object list) throws Throwable {
        List<?> rows = rows(list);
        List<Object> removedRows = UnlockedPickerRows.rowsToRemove(rows, this::specIdOf, kind::isUnlockedId);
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
        int visibleRows = UnlockedPickerRows.visibleRows(remainingRows, builtListHeight, itemHeight, itemPad);
        float shrink = builtListHeight - UnlockedPickerRows.listHeight(visibleRows, itemHeight, itemPad);
        if (shrink <= 0f) {
            return;
        }
        listPosition.setSize(listPosition.getWidth(), builtListHeight - shrink);
        PositionAPI dialogPosition = dialog.getPosition();
        float dialogHeight = dialogPosition.getHeight();
        if (!UiReflection.replaceFirstDeclaredFloat(dialog, kind.pickerClass(), dialogHeight, dialogHeight - shrink)) {
            throw new IllegalStateException("The picker's height field was not found");
        }
        call(dialog, "setSize", dialogPosition.getWidth(), dialogHeight - shrink);
        call(dialog, PLACE_VERTICALLY);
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
