package exiledsector.ui.officerboard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OfficerBoardTooltipTest {

    static Stream<Arguments> fittedShipHeights() {
        float smallerThanTheMinimum = OfficerBoardTooltip.SHIP_MIN_HEIGHT - 30f;
        return Stream.of(
                Arguments.of("an overflowing tooltip shrinks its ship by the overflow", OfficerBoardTooltip.SHIP_MAX_HEIGHT, 60f,
                        OfficerBoardTooltip.SHIP_MAX_HEIGHT - 60f),
                Arguments.of("the ship never shrinks below its minimum height", OfficerBoardTooltip.SHIP_MAX_HEIGHT, 500f,
                        OfficerBoardTooltip.SHIP_MIN_HEIGHT),
                Arguments.of("a ship already smaller than the minimum keeps its height", smallerThanTheMinimum, 100f, smallerThanTheMinimum));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fittedShipHeights")
    void theShipShrinksToFitTheTooltip(String label, float shipHeight, float overflow, float expected) {
        assertEquals(expected, OfficerBoardTooltip.fittedShipHeight(shipHeight, overflow), 1e-4f);
    }

    @Test
    void theShipKeepsRoomForWeaponsAtEachEnd() {
        assertEquals(100f * (1f + OfficerBoardTooltip.SHIP_OVERHANG_SHARE * 2f), OfficerBoardTooltip.withOverhang(100f), 1e-4f);
    }

    static Stream<Arguments> shipZooms() {
        return Stream.of(
                Arguments.of("a small ship is drawn at full size", 30f, 50f, 432f, 1f),
                Arguments.of("a long ship shrinks to the maximum height", 60f, 200f, 432f, OfficerBoardTooltip.SHIP_MAX_HEIGHT / 400f),
                Arguments.of("a wide ship shrinks to the tooltip width", 300f, 100f, 432f, 432f / 600f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shipZooms")
    void theShipIsZoomedToFitTheTooltip(String label, float halfWidth, float halfLength, float contentWidth, float expected) {
        assertEquals(expected, OfficerBoardTooltip.shipZoom(halfWidth, halfLength, contentWidth), 1e-6f);
    }
}
