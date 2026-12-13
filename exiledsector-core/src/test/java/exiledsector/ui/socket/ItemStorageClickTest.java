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

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "a ctrl+shift click on the storage tab, true, false, false, false, false, true",
            "a plain click, false, false, false, false, false, false",
            "a ctrl+shift click in a bench picker, true, true, false, false, false, false",
            "a ctrl+shift click with the bench already open, true, false, true, false, false, false",
            "a ctrl+shift click while disassembling, true, false, false, true, false, false",
            "a ctrl+shift click behind a confirm dialog, true, false, false, false, true, false"
    })
    void ctrlShiftClickOpensTheBenchOnlyFromTheStorageTabWhenNothingElseIsOpen(String situation, boolean shortcutHeld, boolean pickerMode,
                                                                                boolean benchOpen, boolean disassembling, boolean confirmOpen,
                                                                                boolean opensOnBench) {
        assertEquals(opensOnBench, ItemStoragePanel.opensOnBench(shortcutHeld, pickerMode, benchOpen, disassembling, confirmOpen));
    }
}
