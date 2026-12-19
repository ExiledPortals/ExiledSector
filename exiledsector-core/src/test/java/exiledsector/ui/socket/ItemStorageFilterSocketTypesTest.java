package exiledsector.ui.socket;

import exiledsector.items.ItemType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStorageFilterSocketTypesTest {

    @Test
    void wormholeAnchorsAreHiddenByDefault() {
        ItemStorageFilter filter = new ItemStorageFilter();

        assertTrue(filter.showsSocketItemType(ItemType.SUBROUTINE));
        assertTrue(filter.showsSocketItemType(ItemType.HULL_ITEM));
        assertFalse(filter.showsSocketItemType(ItemType.WORMHOLE_ANCHOR));
        assertTrue(filter.isDefault(true, true));
    }

    @Test
    void showingAnchorsTooListsBothAndIsNoLongerTheDefault() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleSocketItemType(ItemType.WORMHOLE_ANCHOR);

        assertTrue(filter.showsSocketItemType(ItemType.SUBROUTINE));
        assertTrue(filter.showsSocketItemType(ItemType.WORMHOLE_ANCHOR));
        assertFalse(filter.isDefault(true, true));
        assertTrue(filter.isDefault(true, false));
    }

    @Test
    void clearingEveryTypeShowsEverything() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleSocketItemType(ItemType.SUBROUTINE);
        filter.toggleSocketItemType(ItemType.HULL_ITEM);

        assertTrue(filter.showsSocketItemType(ItemType.SUBROUTINE));
        assertTrue(filter.showsSocketItemType(ItemType.HULL_ITEM));
        assertTrue(filter.showsSocketItemType(ItemType.WORMHOLE_ANCHOR));
    }

    @Test
    void otherItemTypesAreNeverFilteredByTheSocketTypes() {
        ItemStorageFilter filter = new ItemStorageFilter();

        assertTrue(filter.showsSocketItemType(ItemType.STAR_CHART));
    }

    @Test
    void resetHidesAnchorsAgain() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleSocketItemType(ItemType.WORMHOLE_ANCHOR);
        filter.reset();

        assertFalse(filter.showsSocketItemType(ItemType.WORMHOLE_ANCHOR));
        assertTrue(filter.isDefault(true, true));
    }
}
