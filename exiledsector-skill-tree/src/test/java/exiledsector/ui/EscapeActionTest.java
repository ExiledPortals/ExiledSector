package exiledsector.ui;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EscapeActionTest {

    @ParameterizedTest(name = "{0}, socket {1}, picker {2}, template {3} -> {4}")
    @CsvSource({
            "MODAL, true, true, false, NONE",
            "HYPERSPACE, true, true, false, NONE",
            "ROOT_CHOICE, false, false, false, NONE",
            "CRAFTING_BENCH, true, true, false, SOCKET_PLACEMENT",
            "TREE, true, true, false, SOCKET_PLACEMENT",
            "EXOSHIP_VIEW, true, true, false, SOCKET_PLACEMENT",
            "EXOSHIP_VIEW, false, true, false, CLOSE_CHOICE_PICKER",
            "EXOSHIP_VIEW, false, false, false, STOP_FOLLOWING",
            "EXOSHIP_VIEW, false, false, true, STOP_FOLLOWING",
            "RESEARCH_STATION_VIEW, false, false, false, STOP_FOLLOWING",
            "TREE, false, false, false, NONE",
            "TREE, false, false, true, EXIT_TEMPLATE_MODE",
            "TREE, false, true, true, CLOSE_CHOICE_PICKER"
    })
    void escapeStepsBackThroughTheClosestOpenThingFirst(CanvasMode mode, boolean socketPlacement, boolean choicePickerOpen, boolean templateMode,
                                                         EscapeAction expected) {
        assertEquals(expected, EscapeAction.resolve(mode, socketPlacement, choicePickerOpen, templateMode));
    }
}
