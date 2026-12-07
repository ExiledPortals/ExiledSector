package exiledsector.ui.slipstream;

import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SlipstreamEventTest {

    private static final float STEP = 1f / 30f;
    private static final SlipstreamRoute ROUTE = new SlipstreamRoute(
            List.of(new Vector2f(-6000f, 0f), new Vector2f(0f, 800f), new Vector2f(6000f, 0f)), 400f);
    private static final float CROSSING_SECONDS = 9f;
    private static final float SPEED = ROUTE.length() / CROSSING_SECONDS;

    @Test
    void theStreamIsLaidBehindTheGhostsAndCoversTheRouteOnceTheyCross() {
        SlipstreamEvent event = new SlipstreamEvent(ROUTE, SPEED, 0f, SlipstreamShade.NONE, new Random(4));
        advance(event, CROSSING_SECONDS / 2f);
        float halfway = streamOf(event).laidLength();
        assertTrue(halfway > ROUTE.length() * 0.4f && halfway < ROUTE.length() * 0.6f, "laid " + halfway);

        advance(event, CROSSING_SECONDS);
        assertEquals(ROUTE.length(), streamOf(event).laidLength(), 0.01f);
        assertTrue(streamOf(event).alphaAt(ROUTE.length() / 2f) > 0.9f);
    }

    @Test
    void theStreamLingersAboutThirtySecondsAfterItIsLaidThenDisappears() {
        SlipstreamEvent event = new SlipstreamEvent(ROUTE, SPEED, 0f, SlipstreamShade.NONE, new Random(9));
        float lingerFloor = CROSSING_SECONDS + SlipstreamEvent.LINGER_SECONDS - SlipstreamEvent.LINGER_JITTER_SECONDS;
        advance(event, lingerFloor - 0.1f);
        assertFalse(streamOf(event).isDissolving());
        assertFalse(event.isOver());

        float elapsed = lingerFloor;
        while (!event.isOver() && elapsed < 90f) {
            event.advance(STEP);
            elapsed += STEP;
        }
        assertTrue(event.isOver());
        float latest = CROSSING_SECONDS + SlipstreamEvent.LINGER_SECONDS + SlipstreamEvent.LINGER_JITTER_SECONDS + Slipstream.DISSOLVE_SECONDS
                + Slipstream.MIN_SEGMENT_FADE_OUT_SECONDS + 0.5f;
        assertTrue(elapsed < latest, "lasted " + elapsed);
    }

    @Test
    void theEndsOfTheStreamAreAlwaysInvisible() {
        SlipstreamEvent event = new SlipstreamEvent(ROUTE, SPEED, 0f, SlipstreamShade.NONE, new Random(2));
        advance(event, CROSSING_SECONDS * 2f);
        Slipstream stream = streamOf(event);

        assertEquals(0f, stream.alphaOf(0));
        assertEquals(0f, stream.alphaOf(stream.segments().size() - 1));
    }

    @Test
    void aStreamStartingPartwayIsLaidUpToThereAtOnceAndLingersAsLongAfterItIsLaid() {
        float startDistance = ROUTE.length() / 2f;
        SlipstreamEvent event = new SlipstreamEvent(ROUTE, SPEED, startDistance, SlipstreamShade.NONE, new Random(6));
        event.advance(STEP);
        assertTrue(streamOf(event).laidLength() >= startDistance - ROUTE.width(), "laid " + streamOf(event).laidLength());

        float lingerFloor = CROSSING_SECONDS / 2f + SlipstreamEvent.LINGER_SECONDS - SlipstreamEvent.LINGER_JITTER_SECONDS;
        advance(event, lingerFloor - 0.1f);
        assertEquals(ROUTE.length(), streamOf(event).laidLength(), 0.01f);
        assertFalse(streamOf(event).isDissolving());
    }

    @Test
    void theStreamFadesIntoShadeAndVanishesWhereTheShadeHidesIt() {
        SlipstreamShade darkerEastward = (x, y) -> Math.max(0f, Math.min(1f, -x / 4000f + 0.5f));
        SlipstreamEvent event = new SlipstreamEvent(ROUTE, SPEED, 0f, darkerEastward, new Random(4));
        advance(event, CROSSING_SECONDS * 1.5f);
        Slipstream stream = streamOf(event);

        float west = stream.alphaAt(ROUTE.length() * 0.25f);
        float middle = stream.alphaAt(ROUTE.length() * 0.5f);
        assertTrue(west > 0.9f, "west " + west);
        assertTrue(middle > 0.3f && middle < 0.7f, "middle " + middle);
        assertEquals(0f, stream.alphaAt(ROUTE.length() * 0.8f));
    }

    @Test
    void dissolveOrderSpansZeroToOne() {
        float[] order = Slipstream.dissolveOrder(40, new Random(5));
        float minimum = 1f;
        float maximum = 0f;
        for (float value : order) {
            minimum = Math.min(minimum, value);
            maximum = Math.max(maximum, value);
        }
        assertEquals(0f, minimum, 0.0001f);
        assertEquals(1f, maximum, 0.0001f);
    }

    private static Slipstream streamOf(SlipstreamEvent event) {
        SlipstreamPainter painter = mock(SlipstreamPainter.class);
        event.render(painter, mock(SlipstreamProjection.class), 1f);
        ArgumentCaptor<Slipstream> painted = ArgumentCaptor.forClass(Slipstream.class);
        verify(painter).paintStream(painted.capture(), any(), anyFloat());
        return painted.getValue();
    }

    private static void advance(SlipstreamEvent event, float seconds) {
        for (float elapsed = 0f; elapsed < seconds; elapsed += STEP) {
            event.advance(STEP);
        }
    }
}
