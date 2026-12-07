package exiledsector.i18n;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NumberTextTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "10, 10",
            "-10, -10",
            "0, 0",
            "12.5, 12.5",
            "34.21, 34.21",
            "1e-4, 0.0001",
            "3e9, 3000000000",
            "-2.5e-4, -0.00025"
    })
    void wholeNumbersDropTheDecimalPointAndNothingUsesScientificNotation(float value, String expected) {
        assertEquals(expected, NumberText.format(value));
    }

    @Test
    void doesNotDependOnTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("12.5", NumberText.format(12.5f));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
