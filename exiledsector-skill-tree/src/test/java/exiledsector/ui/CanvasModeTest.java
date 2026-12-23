package exiledsector.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static exiledsector.ui.CanvasMode.Chrome.LINKED_TREES;
import static exiledsector.ui.CanvasMode.Chrome.READOUTS;
import static exiledsector.ui.CanvasMode.Chrome.SCHEMATIC_BUTTONS;
import static exiledsector.ui.CanvasMode.Chrome.STATS_TOGGLE;
import static exiledsector.ui.CanvasMode.Chrome.STORAGE_BUTTON;
import static exiledsector.ui.CanvasMode.Chrome.TEMPLATE_BAR;
import static exiledsector.ui.CanvasModeTest.Flag.CHROME_TOOLTIPS;
import static exiledsector.ui.CanvasModeTest.Flag.CLOSES_STORAGE;
import static exiledsector.ui.CanvasModeTest.Flag.FOLLOWS_A_VIEW;
import static exiledsector.ui.CanvasModeTest.Flag.HIDES_CHROME_THROUGH_TRANSITION;
import static exiledsector.ui.CanvasModeTest.Flag.HOVERS_TREE;
import static exiledsector.ui.CanvasModeTest.Flag.SCROLLS_OUT_INTO_HYPERSPACE;
import static exiledsector.ui.CanvasModeTest.Flag.SHOWS_VOLUME_COMPASS;
import static exiledsector.ui.CanvasModeTest.Flag.SWITCHES_SHIPS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanvasModeTest {

    enum Flag {
        HOVERS_TREE(CanvasMode::hoversTree),
        CHROME_TOOLTIPS(CanvasMode::showsChromeTooltips),
        CLOSES_STORAGE(CanvasMode::closesStorage),
        SWITCHES_SHIPS(CanvasMode::switchesShips),
        SCROLLS_OUT_INTO_HYPERSPACE(CanvasMode::entersHyperspaceOnScrollOut),
        HIDES_CHROME_THROUGH_TRANSITION(CanvasMode::hidesChromeThroughTransition),
        FOLLOWS_A_VIEW(CanvasMode::followsAView),
        SHOWS_VOLUME_COMPASS(CanvasMode::showsVolumeCompass);

        private final Predicate<CanvasMode> check;

        Flag(Predicate<CanvasMode> check) {
            this.check = check;
        }
    }

    private static final Set<CanvasMode.Chrome> ALL_CHROME = EnumSet.allOf(CanvasMode.Chrome.class);
    private static final Set<CanvasMode.Chrome> VIEW_CHROME = EnumSet.of(STATS_TOGGLE, READOUTS, STORAGE_BUTTON, SCHEMATIC_BUTTONS, LINKED_TREES);

    static Stream<Arguments> modes() {
        return Stream.of(
                Arguments.of(CanvasMode.ROOT_CHOICE, EnumSet.of(STATS_TOGGLE, READOUTS), EnumSet.of(STATS_TOGGLE, READOUTS, TEMPLATE_BAR),
                        EnumSet.of(HOVERS_TREE, CHROME_TOOLTIPS, CLOSES_STORAGE, SWITCHES_SHIPS)),
                Arguments.of(CanvasMode.MODAL, EnumSet.noneOf(CanvasMode.Chrome.class), ALL_CHROME, EnumSet.of(CLOSES_STORAGE)),
                Arguments.of(CanvasMode.CRAFTING_BENCH, EnumSet.of(STORAGE_BUTTON), ALL_CHROME, EnumSet.noneOf(Flag.class)),
                Arguments.of(CanvasMode.HYPERSPACE, EnumSet.of(READOUTS), EnumSet.of(READOUTS),
                        EnumSet.of(CHROME_TOOLTIPS, CLOSES_STORAGE, HIDES_CHROME_THROUGH_TRANSITION)),
                Arguments.of(CanvasMode.EXOSHIP_VIEW, VIEW_CHROME, VIEW_CHROME,
                        EnumSet.of(HOVERS_TREE, CHROME_TOOLTIPS, SWITCHES_SHIPS, FOLLOWS_A_VIEW, SHOWS_VOLUME_COMPASS)),
                Arguments.of(CanvasMode.RESEARCH_STATION_VIEW, VIEW_CHROME, VIEW_CHROME,
                        EnumSet.of(HOVERS_TREE, CHROME_TOOLTIPS, SWITCHES_SHIPS, FOLLOWS_A_VIEW)),
                Arguments.of(CanvasMode.TREE, ALL_CHROME, ALL_CHROME,
                        EnumSet.of(HOVERS_TREE, CHROME_TOOLTIPS, SWITCHES_SHIPS, SCROLLS_OUT_INTO_HYPERSPACE, SHOWS_VOLUME_COMPASS)));
    }

    @Test
    void modesResolveInPriorityOrder() {
        assertEquals(CanvasMode.ROOT_CHOICE, CanvasMode.resolve(true, true, true, true, true, true));
        assertEquals(CanvasMode.MODAL, CanvasMode.resolve(false, true, true, true, true, true));
        assertEquals(CanvasMode.CRAFTING_BENCH, CanvasMode.resolve(false, false, true, true, true, true));
        assertEquals(CanvasMode.HYPERSPACE, CanvasMode.resolve(false, false, false, true, true, true));
        assertEquals(CanvasMode.EXOSHIP_VIEW, CanvasMode.resolve(false, false, false, false, true, true));
        assertEquals(CanvasMode.RESEARCH_STATION_VIEW, CanvasMode.resolve(false, false, false, false, false, true));
        assertEquals(CanvasMode.TREE, CanvasMode.resolve(false, false, false, false, false, false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modes")
    void eachModeEnablesShowsAndAllowsItsOwnChromeAndActions(CanvasMode mode, Set<CanvasMode.Chrome> enabled, Set<CanvasMode.Chrome> shown,
                                                            Set<Flag> flags) {
        assertEquals(enabled, chromeWhere(mode::enables));
        assertEquals(shown, chromeWhere(mode::shows));
        Set<Flag> actualFlags = EnumSet.noneOf(Flag.class);
        for (Flag flag : Flag.values()) {
            if (flag.check.test(mode)) {
                actualFlags.add(flag);
            }
        }
        assertEquals(flags, actualFlags);
    }

    @Test
    void everyEnabledChromeElementIsAlsoShown() {
        for (CanvasMode mode : CanvasMode.values()) {
            for (CanvasMode.Chrome chrome : chromeWhere(mode::enables)) {
                assertTrue(mode.shows(chrome), mode + " enables hidden " + chrome);
            }
        }
    }

    private static Set<CanvasMode.Chrome> chromeWhere(Predicate<CanvasMode.Chrome> predicate) {
        Set<CanvasMode.Chrome> matching = EnumSet.noneOf(CanvasMode.Chrome.class);
        for (CanvasMode.Chrome chrome : CanvasMode.Chrome.values()) {
            if (predicate.test(chrome)) {
                matching.add(chrome);
            }
        }
        return matching;
    }
}
