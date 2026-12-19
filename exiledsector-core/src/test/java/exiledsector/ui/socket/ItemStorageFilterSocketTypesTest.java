package exiledsector.ui.socket;

import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStorageFilterSocketTypesTest {

    @Test
    void wormholeAnchorsAreHiddenByDefault() {
        ItemStorageFilter filter = new ItemStorageFilter();

        for (HullItemType hullItemType : HullItemType.values()) {
            assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, hullItemType), hullItemType.name());
        }
        assertFalse(filter.showsSocketItem(ItemType.WORMHOLE_ANCHOR, null));
        assertTrue(filter.isDefault(true, true));
    }

    @Test
    void showingAnchorsTooListsBothAndIsNoLongerTheDefault() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleSocketAnchors();

        assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.SUBROUTINE));
        assertTrue(filter.showsSocketItem(ItemType.WORMHOLE_ANCHOR, null));
        assertFalse(filter.isDefault(true, true));
        assertTrue(filter.isDefault(true, false));
    }

    @Test
    void clearingEveryTypeShowsEverything() {
        ItemStorageFilter filter = new ItemStorageFilter();
        for (HullItemType hullItemType : HullItemType.values()) {
            filter.toggleSocketHullItemType(hullItemType);
        }

        assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.SUBROUTINE));
        assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.BRIDGE));
        assertTrue(filter.showsSocketItem(ItemType.WORMHOLE_ANCHOR, null));
    }

    @Test
    void choosingOneHullItemTypeHidesTheOthers() {
        ItemStorageFilter filter = new ItemStorageFilter();
        for (HullItemType hullItemType : HullItemType.values()) {
            if (hullItemType != HullItemType.DOCTRINE_ARCHIVE) {
                filter.toggleSocketHullItemType(hullItemType);
            }
        }

        assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.DOCTRINE_ARCHIVE));
        assertFalse(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.SUBROUTINE));
        assertFalse(filter.showsSocketItem(ItemType.WORMHOLE_ANCHOR, null));
        assertFalse(filter.isDefault(true, true));
    }

    @Test
    void otherItemTypesAreNeverFilteredByTheSocketTypes() {
        ItemStorageFilter filter = new ItemStorageFilter();

        assertTrue(filter.showsSocketItem(ItemType.STAR_CHART, null));
    }

    @Test
    void resetHidesAnchorsAgain() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleSocketAnchors();
        filter.toggleSocketHullItemType(HullItemType.BRIDGE);
        filter.reset();

        assertFalse(filter.showsSocketItem(ItemType.WORMHOLE_ANCHOR, null));
        assertTrue(filter.showsSocketItem(ItemType.HULL_ITEM, HullItemType.BRIDGE));
        assertTrue(filter.isDefault(true, true));
    }
}
