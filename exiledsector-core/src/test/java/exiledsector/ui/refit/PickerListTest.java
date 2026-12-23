package exiledsector.ui.refit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PickerListTest {

    private static final float ITEM_HEIGHT = 75f;
    private static final float ITEM_PAD = 3f;

    private static float vanillaListHeight(int visibleRows) {
        return 78f * visibleRows - 3f;
    }

    @Test
    void theListShrinksToTheRowsLeft() {
        assertEquals(2, PickerList.visibleRows(2, vanillaListHeight(7), ITEM_HEIGHT, ITEM_PAD));
        assertEquals(vanillaListHeight(2), PickerList.listHeight(2, ITEM_HEIGHT, ITEM_PAD));
    }

    @Test
    void theListNeverGrowsPastTheRowsVanillaGaveIt() {
        assertEquals(6, PickerList.visibleRows(12, vanillaListHeight(6), ITEM_HEIGHT, ITEM_PAD));
    }

    @Test
    void anEmptyListKeepsOneRow() {
        assertEquals(1, PickerList.visibleRows(0, vanillaListHeight(4), ITEM_HEIGHT, ITEM_PAD));
    }
}
