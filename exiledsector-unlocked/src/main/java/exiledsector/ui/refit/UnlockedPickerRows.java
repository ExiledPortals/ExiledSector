package exiledsector.ui.refit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

final class UnlockedPickerRows {

    private UnlockedPickerRows() {
    }

    static List<Object> rowsToRemove(List<?> rows, Function<Object, String> specIdOfRow, Predicate<String> isUnlockedId) {
        List<Object> removedRows = new ArrayList<>();
        for (Object row : rows) {
            if (!isUnlockedId.test(specIdOfRow.apply(row))) {
                removedRows.add(row);
            }
        }
        return removedRows;
    }

    static int visibleRows(int remainingRows, float builtListHeight, float itemHeight, float itemPad) {
        int builtVisibleRows = Math.max(1, Math.round((builtListHeight + itemPad) / (itemHeight + itemPad)));
        return Math.max(1, Math.min(remainingRows, builtVisibleRows));
    }

    static float listHeight(int visibleRows, float itemHeight, float itemPad) {
        return visibleRows * (itemHeight + itemPad) - itemPad;
    }
}
