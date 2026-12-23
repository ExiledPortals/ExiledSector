package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;

import java.util.List;

import static exiledsector.ui.refit.UiReflection.call;

public final class PickerList {

    public static final String REBUILD_PICKER = "notifyFilterChanged";
    public static final String PLACE_PICKER_VERTICALLY = "updateYPosition";
    public static final String PICKER_INNER_PANEL = "getInnerPanel";
    static final String LIST_MARKER = "collapseEmptySlots";
    public static final String ROW_CONTENT_MARKER = "getInfo";

    private PickerList() {
    }

    public static Object of(UIPanelAPI dialog) throws Throwable {
        return UiReflection.childWithMethod(call(dialog, PICKER_INNER_PANEL), LIST_MARKER, 0);
    }

    public static UIPanelAPI rowContent(Object row) throws Throwable {
        for (Object value : UiReflection.fieldValuesWithMethod(call(row, "getRenderer"), ROW_CONTENT_MARKER, 0)) {
            if (value instanceof UIPanelAPI content) {
                return content;
            }
        }
        return null;
    }

    public static List<?> rows(Object list) throws Throwable {
        return call(list, "getItems") instanceof List<?> rows ? rows : List.of();
    }

    // unchecked: the list panel's getItems hands out its own raw list of row buttons, which the reorder refills
    @SuppressWarnings("unchecked")
    public static void reorder(Object list, List<?> orderedRows) throws Throwable {
        if (!(call(list, "getItems") instanceof List<?> rows) || rows.equals(orderedRows)) {
            return;
        }
        List<Object> liveRows = (List<Object>) rows;
        liveRows.clear();
        liveRows.addAll(orderedRows);
        call(list, LIST_MARKER);
    }

    public static void removeRows(UIPanelAPI dialog, Class<?> pickerClass, Object list, List<?> removedRows) throws Throwable {
        if (removedRows.isEmpty()) {
            return;
        }
        for (Object row : removedRows) {
            call(list, "removeItem", row);
        }
        List<?> rows = rows(list);
        call(list, rows.isEmpty() ? "clear" : LIST_MARKER);
        shrinkTo(dialog, pickerClass, list, rows.size());
    }

    public static void growDialog(UIPanelAPI dialog, Class<?> pickerClass, float extraHeight) throws Throwable {
        PositionAPI dialogPosition = dialog.getPosition();
        float dialogHeight = dialogPosition.getHeight();
        if (!UiReflection.replaceFirstDeclaredFloat(dialog, pickerClass, dialogHeight, dialogHeight + extraHeight)) {
            throw new IllegalStateException("The picker's height field was not found");
        }
        call(dialog, "setSize", dialogPosition.getWidth(), dialogHeight + extraHeight);
        call(dialog, PLACE_PICKER_VERTICALLY);
    }

    public static void dropRowsToFit(UIPanelAPI dialog, Class<?> pickerClass, Object list, float excessHeight) throws Throwable {
        if (excessHeight <= 0f || !(list instanceof UIComponentAPI listComponent)) {
            return;
        }
        float itemHeight = ((Number) call(list, "getItemHeight")).floatValue();
        float itemPad = ((Number) call(list, "getItemPad")).floatValue();
        int builtVisibleRows = visibleRows(Integer.MAX_VALUE, listComponent.getPosition().getHeight(), itemHeight, itemPad);
        int droppedRows = (int) Math.ceil(excessHeight / (itemHeight + itemPad));
        shrinkTo(dialog, pickerClass, list, Math.max(1, builtVisibleRows - droppedRows));
    }

    static int visibleRows(int remainingRows, float builtListHeight, float itemHeight, float itemPad) {
        int builtVisibleRows = Math.max(1, Math.round((builtListHeight + itemPad) / (itemHeight + itemPad)));
        return Math.max(1, Math.min(remainingRows, builtVisibleRows));
    }

    static float listHeight(int visibleRows, float itemHeight, float itemPad) {
        return visibleRows * (itemHeight + itemPad) - itemPad;
    }

    private static void shrinkTo(UIPanelAPI dialog, Class<?> pickerClass, Object list, int remainingRows) throws Throwable {
        if (!(list instanceof UIComponentAPI listComponent)) {
            return;
        }
        float itemHeight = ((Number) call(list, "getItemHeight")).floatValue();
        float itemPad = ((Number) call(list, "getItemPad")).floatValue();
        PositionAPI listPosition = listComponent.getPosition();
        float builtListHeight = listPosition.getHeight();
        float shrink = builtListHeight - listHeight(visibleRows(remainingRows, builtListHeight, itemHeight, itemPad), itemHeight, itemPad);
        if (shrink <= 0f) {
            return;
        }
        listPosition.setSize(listPosition.getWidth(), builtListHeight - shrink);
        growDialog(dialog, pickerClass, -shrink);
    }
}
