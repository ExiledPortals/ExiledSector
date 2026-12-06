package exiledsector.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmoothZoomTest {

    private static final float SETTLE_SECONDS = 10f;

    private static SmoothZoom zoomAt(float zoom) {
        return new SmoothZoom(zoom, SmoothZoom.MIN_ZOOM, SmoothZoom.MAX_ZOOM);
    }

    @Test
    void scrollingMovesTheTargetButNotTheCurrentZoomUntilItAdvances() {
        SmoothZoom zoom = zoomAt(1f);

        zoom.scroll(true);

        assertEquals(1f, zoom.current());
        zoom.advance(SETTLE_SECONDS);
        assertEquals(SmoothZoom.STEP, zoom.current(), 1e-6f);
    }

    @Test
    void theZoomEasesTowardTheTargetAndSettlesExactlyOnIt() {
        SmoothZoom zoom = zoomAt(1f);
        zoom.scroll(true);

        zoom.advance(1f / 60f);
        float afterOneFrame = zoom.current();
        assertTrue(afterOneFrame > 1f && afterOneFrame < SmoothZoom.STEP);

        for (int frame = 0; frame < 120; frame++) {
            zoom.advance(1f / 60f);
        }
        assertEquals(SmoothZoom.STEP, zoom.current());
    }

    @Test
    void severalTicksInOneFrameStackOnTheTargetInsteadOfJumping() {
        SmoothZoom zoom = zoomAt(1f);

        zoom.scroll(false);
        zoom.scroll(false);
        zoom.scroll(false);

        assertEquals(1f, zoom.current());
        zoom.advance(SETTLE_SECONDS);
        assertEquals(1f / (SmoothZoom.STEP * SmoothZoom.STEP * SmoothZoom.STEP), zoom.current(), 1e-5f);
    }

    @Test
    void theTargetStaysWithinTheZoomLimits() {
        SmoothZoom zoom = zoomAt(1f);
        for (int tick = 0; tick < 100; tick++) {
            zoom.scroll(true);
        }
        zoom.advance(SETTLE_SECONDS);
        assertEquals(SmoothZoom.MAX_ZOOM, zoom.current());

        for (int tick = 0; tick < 200; tick++) {
            zoom.scroll(false);
        }
        zoom.advance(SETTLE_SECONDS);
        assertEquals(SmoothZoom.MIN_ZOOM, zoom.current());
    }

    @Test
    void aCustomMinimumLetsTheZoomGoFurtherOut() {
        SmoothZoom zoom = new SmoothZoom(1f, 0.05f, 1f);
        for (int tick = 0; tick < 200; tick++) {
            zoom.scroll(false);
        }
        zoom.advance(SETTLE_SECONDS);

        assertEquals(0.05f, zoom.current());
        assertTrue(zoom.isSettledAtMinimum());
        zoom.aimAt(0.01f);
        assertTrue(zoom.isSettledAtMinimum());
    }

    @Test
    void zoomingAboutTheCursorKeepsTheWorldPointUnderItInPlace() {
        float zoom = 0.5f;
        float pan = 40f;
        float cursor = 300f;
        float worldUnderCursor = (cursor - pan) / zoom;

        float newZoom = zoom * SmoothZoom.STEP;
        float newPan = SmoothZoom.panAbout(pan, cursor, newZoom / zoom);

        assertEquals(cursor, newPan + worldUnderCursor * newZoom, 1e-3f);
    }

    @Test
    void zoomingAboutTheCentreJustScalesThePan() {
        assertEquals(44f, SmoothZoom.panAbout(40f, 0f, 1.1f), 1e-4f);
    }

    @Test
    void jumpingSetsBothTheCurrentZoomAndTheTarget() {
        SmoothZoom zoom = zoomAt(1f);
        zoom.scroll(true);

        zoom.jumpTo(0.5f);

        assertEquals(0.5f, zoom.current());
        zoom.advance(SETTLE_SECONDS);
        assertEquals(0.5f, zoom.current());
    }

    @Test
    void aCustomCeilingStopsScrollingAndAimingInPastIt() {
        SmoothZoom zoom = new SmoothZoom(0.7f, SmoothZoom.MIN_ZOOM, 0.8f);

        zoom.scroll(true);
        zoom.scroll(true);
        zoom.advance(SETTLE_SECONDS);
        assertEquals(0.8f, zoom.current());

        zoom.aimAt(2f);
        zoom.advance(SETTLE_SECONDS);
        assertEquals(0.8f, zoom.current());
    }
}
