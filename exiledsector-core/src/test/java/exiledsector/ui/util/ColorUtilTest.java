package exiledsector.ui.util;

import org.apache.log4j.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.awt.Color;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorUtilTest {

    private static final Color FALLBACK = new Color(1, 2, 3);
    private static final Logger LOGGER = Logger.getLogger(ColorUtilTest.class);

    static Stream<Arguments> hexInputs() {
        return Stream.of(
                Arguments.of("6 digits are opaque", "FF00AA", new Color(0xFF, 0x00, 0xAA, 0xFF)),
                Arguments.of("8 digits carry alpha first", "80FF00AA", new Color(0xFF, 0x00, 0xAA, 0x80)),
                Arguments.of("a leading hash is stripped", "#FF00AA", new Color(0xFF, 0x00, 0xAA)),
                Arguments.of("null falls back", null, FALLBACK),
                Arguments.of("empty falls back", "", FALLBACK),
                Arguments.of("invalid falls back", "not-a-color", FALLBACK));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hexInputs")
    void parsesHexOrFallsBack(String situation, String hex, Color expected) {
        assertEquals(expected, ColorUtil.parseHexColor(hex, FALLBACK));
    }

    @Test
    void lighteningMovesEachChannelTowardsWhite() {
        assertEquals(new Color(250, 203, 143), ColorUtil.lighten(new Color(245, 150, 30), 0.5f));
        assertEquals(Color.WHITE, ColorUtil.lighten(Color.BLACK, 1f));
    }

    @Test
    void loggingOverloadReturnsFallbackAndDoesNotThrowOnInvalidHex() {
        Color color = ColorUtil.parseHexColor("not-a-color", FALLBACK, LOGGER, "testField");

        assertEquals(FALLBACK, color);
    }
}
