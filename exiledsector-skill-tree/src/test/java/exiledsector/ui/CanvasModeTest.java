package exiledsector.ui;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanvasModeTest {

    @Test
    void rootChoiceOutranksEveryOtherMode() {
        assertEquals(CanvasMode.ROOT_CHOICE, CanvasMode.resolve(true, true, true, true, true, true));
    }

    @Test
    void modesResolveInPriorityOrder() {
        assertEquals(CanvasMode.MODAL, CanvasMode.resolve(false, true, true, true, true, true));
        assertEquals(CanvasMode.CRAFTING_BENCH, CanvasMode.resolve(false, false, true, true, true, true));
        assertEquals(CanvasMode.HYPERSPACE, CanvasMode.resolve(false, false, false, true, true, true));
        assertEquals(CanvasMode.EXOSHIP_VIEW, CanvasMode.resolve(false, false, false, false, true, true));
        assertEquals(CanvasMode.RESEARCH_STATION_VIEW, CanvasMode.resolve(false, false, false, false, false, true));
        assertEquals(CanvasMode.TREE, CanvasMode.resolve(false, false, false, false, false, false));
    }

    @Test
    void theStatsToggleWorksWhileChoosingARoot() {
        assertEquals(EnumSet.of(CanvasMode.Chrome.STATS_TOGGLE, CanvasMode.Chrome.READOUTS), enabledIn(CanvasMode.ROOT_CHOICE));
    }

    @Test
    void theTreeEnablesAllChrome() {
        assertEquals(EnumSet.allOf(CanvasMode.Chrome.class), enabledIn(CanvasMode.TREE));
    }

    @Test
    void blockingModesLeaveOnlyTheirOwnChromeLive() {
        assertEquals(EnumSet.noneOf(CanvasMode.Chrome.class), enabledIn(CanvasMode.MODAL));
        assertEquals(EnumSet.of(CanvasMode.Chrome.STORAGE_BUTTON), enabledIn(CanvasMode.CRAFTING_BENCH));
        assertEquals(EnumSet.of(CanvasMode.Chrome.READOUTS), enabledIn(CanvasMode.HYPERSPACE));
    }

    @Test
    void everyEnabledChromeElementIsAlsoShown() {
        for (CanvasMode mode : CanvasMode.values()) {
            for (CanvasMode.Chrome chrome : enabledIn(mode)) {
                assertTrue(mode.shows(chrome), mode + " enables hidden " + chrome);
            }
        }
    }

    @Test
    void hyperspaceAndRootChoiceHideTheSearchBar() {
        assertFalse(CanvasMode.HYPERSPACE.shows(CanvasMode.Chrome.SEARCH));
        assertFalse(CanvasMode.ROOT_CHOICE.shows(CanvasMode.Chrome.SEARCH));
        assertTrue(CanvasMode.CRAFTING_BENCH.shows(CanvasMode.Chrome.SEARCH));
        assertTrue(CanvasMode.MODAL.shows(CanvasMode.Chrome.READOUTS));
    }

    @Test
    void theStorageButtonIsHiddenWhileChoosingARoot() {
        assertFalse(CanvasMode.ROOT_CHOICE.shows(CanvasMode.Chrome.STORAGE_BUTTON));
        assertTrue(CanvasMode.TREE.shows(CanvasMode.Chrome.STORAGE_BUTTON));
    }

    @Test
    void onlyHyperspaceHidesChromeThroughItsOwnTransition() {
        assertEquals(EnumSet.of(CanvasMode.HYPERSPACE), matching(CanvasMode::hidesChromeThroughTransition));
    }

    @Test
    void onlyTreeLikeModesHoverNodes() {
        assertTrue(CanvasMode.TREE.hoversTree());
        assertTrue(CanvasMode.ROOT_CHOICE.hoversTree());
        assertFalse(CanvasMode.MODAL.hoversTree());
        assertFalse(CanvasMode.CRAFTING_BENCH.hoversTree());
        assertFalse(CanvasMode.HYPERSPACE.hoversTree());
    }

    @Test
    void chromeTooltipsAreHiddenUnderModalsAndTheCraftingBench() {
        assertFalse(CanvasMode.MODAL.showsChromeTooltips());
        assertFalse(CanvasMode.CRAFTING_BENCH.showsChromeTooltips());
        assertTrue(CanvasMode.HYPERSPACE.showsChromeTooltips());
        assertTrue(CanvasMode.ROOT_CHOICE.showsChromeTooltips());
    }

    @Test
    void storageClosesWhenTheTreeIsUnreachable() {
        assertEquals(EnumSet.of(CanvasMode.ROOT_CHOICE, CanvasMode.MODAL, CanvasMode.HYPERSPACE),
                matching(CanvasMode::closesStorage));
    }

    @Test
    void theFleetShipListOpensWheneverTheTreeIsReachable() {
        assertEquals(EnumSet.of(CanvasMode.TREE, CanvasMode.ROOT_CHOICE, CanvasMode.EXOSHIP_VIEW,
                CanvasMode.RESEARCH_STATION_VIEW), matching(CanvasMode::switchesShips));
    }

    @Test
    void onlyTheIdleTreeScrollsOutIntoHyperspace() {
        assertEquals(EnumSet.of(CanvasMode.TREE), matching(CanvasMode::entersHyperspaceOnScrollOut));
    }

    @Test
    void viewingTheExoshipHidesTheTemplateBarAndSearchButKeepsStorageAndSchematics() {
        assertEquals(EnumSet.of(CanvasMode.Chrome.STATS_TOGGLE, CanvasMode.Chrome.READOUTS, CanvasMode.Chrome.STORAGE_BUTTON,
                        CanvasMode.Chrome.SCHEMATIC_BUTTONS),
                enabledIn(CanvasMode.EXOSHIP_VIEW));
        assertFalse(CanvasMode.EXOSHIP_VIEW.shows(CanvasMode.Chrome.TEMPLATE_BAR));
        assertFalse(CanvasMode.EXOSHIP_VIEW.shows(CanvasMode.Chrome.SEARCH));
        assertTrue(CanvasMode.EXOSHIP_VIEW.shows(CanvasMode.Chrome.STORAGE_BUTTON));
        assertTrue(CanvasMode.EXOSHIP_VIEW.hoversTree());
    }

    @Test
    void viewingTheResearchStationEnablesTheSameChromeAsTheExoship() {
        assertEquals(enabledIn(CanvasMode.EXOSHIP_VIEW), enabledIn(CanvasMode.RESEARCH_STATION_VIEW));
        assertTrue(CanvasMode.RESEARCH_STATION_VIEW.hoversTree());
        assertTrue(CanvasMode.RESEARCH_STATION_VIEW.followsAView());
        assertFalse(CanvasMode.TREE.followsAView());
    }

    @Test
    void theTutorialButtonWorksOnlyOnTheIdleTree() {
        Set<CanvasMode> enabling = matching(mode -> mode.enables(CanvasMode.Chrome.TUTORIAL_BUTTON));

        assertEquals(EnumSet.of(CanvasMode.TREE), enabling);
        assertFalse(CanvasMode.ROOT_CHOICE.shows(CanvasMode.Chrome.TUTORIAL_BUTTON));
        assertFalse(CanvasMode.HYPERSPACE.shows(CanvasMode.Chrome.TUTORIAL_BUTTON));
        assertFalse(CanvasMode.EXOSHIP_VIEW.shows(CanvasMode.Chrome.TUTORIAL_BUTTON));
    }

    private static Set<CanvasMode.Chrome> enabledIn(CanvasMode mode) {
        Set<CanvasMode.Chrome> enabled = EnumSet.noneOf(CanvasMode.Chrome.class);
        for (CanvasMode.Chrome chrome : CanvasMode.Chrome.values()) {
            if (mode.enables(chrome)) {
                enabled.add(chrome);
            }
        }
        return enabled;
    }

    private static Set<CanvasMode> matching(Predicate<CanvasMode> predicate) {
        Set<CanvasMode> modes = EnumSet.noneOf(CanvasMode.class);
        for (CanvasMode mode : CanvasMode.values()) {
            if (predicate.test(mode)) {
                modes.add(mode);
            }
        }
        return modes;
    }
}
