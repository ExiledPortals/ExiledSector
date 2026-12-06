package exiledsector.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipPartsStateTest {

    private static final float TOLERANCE = 1e-4f;
    private static final float FRAME = 0.016f;
    private static final int SHOWN_PART = 0;
    private static final int OTHER_PART = 1;

    private static ShipPartsState shownState() {
        ShipPartsState state = new ShipPartsState(3, SHOWN_PART);
        state.advance(FRAME, true, ShipPartsLayout.NO_PART, false);
        return state;
    }

    @Test
    void theDisplayAppearsAtOnceWhenTheScreenOpensAndTakesClicks() {
        ShipPartsState state = shownState();

        assertEquals(1f, state.visibility());
        assertTrue(state.interactive());
        assertFalse(state.isExpanded());
    }

    @Test
    void clickingTheCollapsedShipEnlargesItOverTheExpandTime() {
        ShipPartsState state = shownState();

        assertEquals(ShipPartsState.Click.EXPAND, state.click(ShipPartsLayout.NO_PART, false));
        state.advance(ShipPartsState.EXPAND_SECONDS / 2f, true, ShipPartsLayout.NO_PART, false);

        assertTrue(state.isExpanded());
        assertEquals(0.5f, state.explodeShare(), TOLERANCE);
        state.advance(ShipPartsState.EXPAND_SECONDS, true, ShipPartsLayout.NO_PART, false);
        assertEquals(1f, state.explodeShare(), TOLERANCE);
    }

    @Test
    void clickingTheOpenPartOrNoPartCollapsesTheEnlargedShip() {
        ShipPartsState state = shownState();
        state.click(ShipPartsLayout.NO_PART, false);

        assertEquals(ShipPartsState.Click.COLLAPSE, state.click(SHOWN_PART, true));
        assertFalse(state.isExpanded());
        state.click(ShipPartsLayout.NO_PART, false);
        assertEquals(ShipPartsState.Click.COLLAPSE, state.click(ShipPartsLayout.NO_PART, false));
        assertFalse(state.isExpanded());
    }

    @Test
    void clickingAnotherPartSwapsToItsTreeAndKeepsTheShipEnlarged() {
        ShipPartsState state = shownState();
        state.click(ShipPartsLayout.NO_PART, false);

        assertEquals(ShipPartsState.Click.SWAP, state.click(OTHER_PART, true));
        assertTrue(state.isExpanded());
    }

    @Test
    void aPartWithoutItsOwnTreeRefusesTheClick() {
        ShipPartsState state = shownState();
        state.click(ShipPartsLayout.NO_PART, false);

        assertEquals(ShipPartsState.Click.REFUSE, state.click(OTHER_PART, false));
        assertTrue(state.isExpanded());
    }

    @Test
    void collapsingReportsWhetherThereWasAnythingToCollapse() {
        ShipPartsState state = shownState();

        assertFalse(state.collapse());
        state.click(ShipPartsLayout.NO_PART, false);
        assertTrue(state.collapse());
        assertFalse(state.isExpanded());
    }

    @Test
    void hidingTheDisplayCollapsesItAndStopsClicksWhileItFades() {
        ShipPartsState state = shownState();
        state.click(ShipPartsLayout.NO_PART, false);

        state.advance(ShipPartsState.SHOW_SECONDS / 4f, false, ShipPartsLayout.NO_PART, false);

        assertFalse(state.isExpanded());
        assertFalse(state.interactive());
        assertEquals(0.75f, state.visibility(), TOLERANCE);
    }

    @Test
    void enlargedPartsAreDulledUntilHoveredAndTheOpenPartOnlyHalfAsMuch() {
        ShipPartsState state = new ShipPartsState(3, SHOWN_PART);
        state.startExpanded();
        state.advance(FRAME, true, ShipPartsLayout.NO_PART, false);

        assertEquals(1f, state.dim(OTHER_PART), TOLERANCE);
        assertEquals(ShipPartsState.SHOWN_PART_DIM_SHARE, state.dim(SHOWN_PART), TOLERANCE);
        assertEquals(0f, state.glow(OTHER_PART), TOLERANCE);

        state.advance(ShipPartsState.HOVER_SECONDS, true, OTHER_PART, true);

        assertEquals(OTHER_PART, state.hoveredPart());
        assertEquals(0f, state.dim(OTHER_PART), TOLERANCE);
        assertEquals(1f, state.glow(OTHER_PART), TOLERANCE);
        assertEquals(1f, state.dim(2), TOLERANCE);
    }

    @Test
    void theCollapsedShipIsNeverDulledAndGlowsWholeWhenPointedAt() {
        ShipPartsState state = shownState();

        state.advance(ShipPartsState.HOVER_SECONDS, true, OTHER_PART, true);

        assertEquals(ShipPartsLayout.NO_PART, state.hoveredPart());
        assertEquals(0f, state.dim(OTHER_PART), TOLERANCE);
        assertEquals(1f, state.glow(OTHER_PART), TOLERANCE);
        assertEquals(1f, state.glow(SHOWN_PART), TOLERANCE);
    }
}
