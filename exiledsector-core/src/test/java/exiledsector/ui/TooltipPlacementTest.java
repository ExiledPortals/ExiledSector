package exiledsector.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TooltipPlacementTest {

    private static final float MARGIN = SkillTreePanelStyle.TOOLTIP_SCREEN_MARGIN;

    static Stream<Arguments> horizontalPlacements() {
        return Stream.of(
                Arguments.of("fits right of the cursor", 500f, 400f, 1920f, 518f),
                Arguments.of("flips left of the cursor at the right edge", 1700f, 400f, 1920f, 1282f),
                Arguments.of("too wide for either side stays on screen", 300f, 1000f, 1200f, MARGIN));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("horizontalPlacements")
    void tooltipLeft(String situation, float mouseX, float boxWidth, float screenWidth, float expectedLeft) {
        assertEquals(expectedLeft, SkillTreePanelStyle.tooltipLeft(mouseX, boxWidth, screenWidth));
    }

    static Stream<Arguments> verticalPlacements() {
        return Stream.of(
                Arguments.of("fits below the cursor", 500f, 200f, 768f, 282f),
                Arguments.of("stops on the margin at the bottom edge", 100f, 400f, 768f, MARGIN),
                Arguments.of("taller than the screen sits on the margin", 700f, 900f, 768f, MARGIN));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("verticalPlacements")
    void tooltipBottom(String situation, float mouseY, float boxHeight, float screenHeight, float expectedBottom) {
        assertEquals(expectedBottom, SkillTreePanelStyle.tooltipBottom(mouseY, boxHeight, screenHeight));
    }
}
