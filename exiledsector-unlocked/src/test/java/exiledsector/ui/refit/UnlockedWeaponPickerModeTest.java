package exiledsector.ui.refit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedWeaponPickerModeTest {

    @Test
    void thePickerOpensOnTheStandardList() {
        assertFalse(UnlockedWeaponPickerMode.unlockedChosen());
    }

    @Test
    void theChoiceIsRememberedUntilTheRefitScreenIsLeft() {
        UnlockedWeaponPickerMode.choose(true);
        assertTrue(UnlockedWeaponPickerMode.unlockedChosen());

        UnlockedWeaponPickerMode.forget();

        assertFalse(UnlockedWeaponPickerMode.unlockedChosen());
    }

    @Test
    void choosingStandardAgainReplacesTheUnlockedChoice() {
        UnlockedWeaponPickerMode.choose(true);

        UnlockedWeaponPickerMode.choose(false);

        assertFalse(UnlockedWeaponPickerMode.unlockedChosen());
    }
}
