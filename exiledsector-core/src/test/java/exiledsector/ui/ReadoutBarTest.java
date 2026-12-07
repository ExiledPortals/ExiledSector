package exiledsector.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReadoutBarTest {

    @ParameterizedTest(name = "{0} of {1} fills {2}")
    @CsvSource({
            "0, 100, 0",
            "25, 100, 0.25",
            "100, 100, 1",
            "140, 100, 1",
            "-5, 100, 0",
            "3, 0, 0"
    })
    void theBarFillsInProportionWithoutLeavingTheBarAndStaysEmptyWithNoMaximum(float value, float maximum, float expectedFraction) {
        assertEquals(expectedFraction, ReadoutBar.fillFraction(value, maximum), 1e-6f);
    }
}
