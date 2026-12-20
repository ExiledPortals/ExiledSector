package exiledsector.ui.socket;

import exiledsector.items.HullItemType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStorageFilterTypesTest {

    @Test
    void noHullItemTypeChosenIsTheDefault() {
        ItemStorageFilter filter = new ItemStorageFilter();

        assertTrue(filter.hullItemTypes.isEmpty());
        assertTrue(filter.isDefault(true));
    }

    @Test
    void choosingAHullItemTypeLeavesTheDefaultUntilReset() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleHullItemType(HullItemType.DOCTRINE_ARCHIVE);

        assertFalse(filter.isDefault(true));

        filter.reset();

        assertTrue(filter.hullItemTypes.isEmpty());
        assertTrue(filter.isDefault(true));
    }
}
