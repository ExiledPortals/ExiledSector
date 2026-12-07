package exiledsector.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeViewportTest {

    @Test
    void worldCoordinatesAreScaledByZoomAroundTheCenterWithYPointingUp() {
        TreeViewport viewport = unboundedView(400f, 300f, 2f);

        assertEquals(400f, viewport.screenX(0f));
        assertEquals(300f, viewport.screenY(0f));
        assertEquals(420f, viewport.screenX(10f));
        assertEquals(280f, viewport.screenY(10f));
        assertEquals(390f, viewport.screenX(-5f));
    }

    @Test
    void screenPointsMapBackToTheWorldPointsTheyShow() {
        TreeViewport viewport = unboundedView(400f, 300f, 2f);

        assertEquals(10f, viewport.worldX(420f));
        assertEquals(10f, viewport.worldY(280f));
        assertEquals(-5f, viewport.worldX(390f));
    }

    @Test
    void aShiftedViewportDrawsTheWorldMovedByTheShiftAndKeepsItsBounds() {
        TreeViewport viewport = new TreeViewport(400f, 300f, 2f, 0f, 0f, 800f, 600f);

        TreeViewport shifted = viewport.shiftedBy(10f, 5f);

        assertEquals(viewport.screenX(10f), shifted.screenX(0f));
        assertEquals(viewport.screenY(5f), shifted.screenY(0f));
        assertEquals(new TreeViewport(420f, 290f, 2f, 0f, 0f, 800f, 600f), shifted);
    }

    @Test
    void somethingIsVisibleWhenItsExtentTouchesThePanel() {
        TreeViewport viewport = new TreeViewport(400f, 300f, 1f, 0f, 0f, 800f, 600f);

        assertTrue(viewport.isVisible(400f, 300f, 1f));
        assertTrue(viewport.isVisible(-20f, 300f, 25f));
        assertFalse(viewport.isVisible(-20f, 300f, 15f));
        assertFalse(viewport.overlaps(810f, 0f, 900f, 600f));
        assertTrue(viewport.overlaps(790f, 590f, 900f, 700f));
    }

    @Test
    void aViewportWithoutBoundsShowsEverything() {
        assertTrue(unboundedView(0f, 0f, 1f).isVisible(1e9f, -1e9f, 1f));
    }

    private static TreeViewport unboundedView(float centerX, float centerY, float zoom) {
        return new TreeViewport(centerX, centerY, zoom, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY);
    }
}
