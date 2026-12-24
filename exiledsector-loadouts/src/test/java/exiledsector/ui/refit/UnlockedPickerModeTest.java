package exiledsector.ui.refit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedPickerModeTest {

    @Test
    void thePickerOpensOnTheStandardList() {
        assertFalse(UnlockedPickerMode.unlockedChosen());
    }

    @Test
    void theChoiceIsRememberedUntilTheRefitScreenIsLeft() {
        UnlockedPickerMode.choose(true);
        assertTrue(UnlockedPickerMode.unlockedChosen());

        UnlockedPickerMode.forget();

        assertFalse(UnlockedPickerMode.unlockedChosen());
    }

    @Test
    void choosingStandardAgainReplacesTheUnlockedChoice() {
        UnlockedPickerMode.choose(true);

        UnlockedPickerMode.choose(false);

        assertFalse(UnlockedPickerMode.unlockedChosen());
    }
}
