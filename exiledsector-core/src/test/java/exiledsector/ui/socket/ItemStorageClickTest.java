package exiledsector.ui.socket;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemStorageClickTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "a free item, false, false, false, true",
            "a free item while disassembling, false, true, true, true",
            "an installed item loading into the bench, true, true, false, true",
            "an installed item being placed, true, false, false, false",
            "an installed item while disassembling, true, true, true, false"
    })
    void onlyFreeItemsAndInstalledItemsLoadingIntoTheBenchAreClickable(String situation, boolean installed, boolean loadsIntoBench,
                                                                       boolean disassembling, boolean clickable) {
        assertEquals(clickable, ItemStoragePanel.clickable(installed, loadsIntoBench, disassembling));
    }
}
