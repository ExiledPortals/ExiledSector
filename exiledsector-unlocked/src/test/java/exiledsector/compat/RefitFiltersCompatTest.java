package exiledsector.compat;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefitFiltersCompatTest {

    public static class CompletePicker {

        public Object notifyFilterChanged() {
            return this;
        }

        public Object updateYPosition() {
            return this;
        }

        public Object getInnerPanel() {
            return this;
        }

        public Object getSlotButton() {
            return this;
        }
    }

    public static class PickerWithoutPlacement {

        public Object notifyFilterChanged() {
            return this;
        }

        public Object getInnerPanel() {
            return this;
        }

        public Object getSlotButton() {
            return this;
        }
    }

    @Test
    void aPickerWithEveryMethodBothModsCallReportsNothing() {
        assertEquals(List.of(), RefitFiltersCompat.missingPickerMethods(CompletePicker.class.getName()));
    }

    @Test
    void eachMissingPickerMethodIsReported() {
        List<String> missing = RefitFiltersCompat.missingPickerMethods(PickerWithoutPlacement.class.getName());

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("updateYPosition"));
    }

    @Test
    void aMissingPickerClassIsReportedOnce() {
        List<String> missing = RefitFiltersCompat.missingPickerMethods("com.fs.starfarer.coreui.refit.NoSuchPicker");

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("NoSuchPicker"));
    }

    @Test
    void bothPickersAreChecked() {
        List<String> missing = RefitFiltersCompat.missingPickerMethods(CompletePicker.class.getName(), "com.fs.starfarer.coreui.refit.NoSuchFighterPicker");

        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("NoSuchFighterPicker"));
    }

    @Test
    void theTargetNamesItsModAndTestedVersion() {
        assertEquals(List.of(RefitFiltersCompat.MOD_ID), RefitFiltersCompat.TARGET.modIds());
        assertEquals(List.of("4.0.0"), RefitFiltersCompat.TARGET.testedVersions());
    }
}
