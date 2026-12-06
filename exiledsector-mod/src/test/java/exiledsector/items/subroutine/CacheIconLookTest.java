package exiledsector.items.subroutine;

import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class CacheIconLookTest {

    private static final String CACHE = "cache_icon_test";

    @BeforeEach
    void setUp() throws Exception {
        JSONArray rows = new JSONArray().put(ItemFixtures.subroutineRow(CACHE, SubroutineKind.MODSPEC_CACHE));
        TestItemRows.register(rows);
        ModspecCaches.register(rows);
    }

    @Test
    void aCacheShowsItsStillIcon() {
        CargoIconLook look = CargoIconLooks.forItem(new ItemStore().add(ItemDefinitions.get(CACHE), 11L));

        assertFalse(look.ownArt());
    }
}
