package exiledsector.ui.refit;

import exiledsector.items.weapon.UnlockedWeaponSpecs;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class UnlockedWeaponPickerRows {

    private UnlockedWeaponPickerRows() {
    }

    static List<Object> rowsToRemove(List<?> rows, Function<Object, String> weaponIdOfRow) {
        List<Object> removedRows = new ArrayList<>();
        for (Object row : rows) {
            if (!UnlockedWeaponSpecs.isUnlockedWeaponId(weaponIdOfRow.apply(row))) {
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
