package exiledsector.ui.refit.filter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TraitChoiceTest {

    @Test
    void untickingOneSideLeavesTheOther() {
        assertEquals(TraitChoice.WITHOUT, TraitChoice.ANY.afterClicking(true));
        assertEquals(TraitChoice.WITH, TraitChoice.ANY.afterClicking(false));
    }

    @Test
    void tickingTheHiddenSideShowsBothAgain() {
        assertEquals(TraitChoice.ANY, TraitChoice.WITHOUT.afterClicking(true));
        assertEquals(TraitChoice.ANY, TraitChoice.WITH.afterClicking(false));
    }

    @Test
    void untickingTheOnlyShownSideSwapsToTheOther() {
        assertEquals(TraitChoice.WITH, TraitChoice.WITHOUT.afterClicking(false));
        assertEquals(TraitChoice.WITHOUT, TraitChoice.WITH.afterClicking(true));
    }
}
