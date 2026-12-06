package exiledsector.ui.slipstream;

import exiledsector.ui.TreeViewport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

class SlipstreamSkyTest {

    private static final SlipstreamSky.Pace PACE = new SlipstreamSky.Pace(5f, 5f, 50f, 50f, 1f);
    private static final TreeViewport VIEWPORT = new TreeViewport(500f, 400f, 0.5f, 0f, 0f, 1000f, 800f);
    private static final SlipstreamRoute ROUTE = new SlipstreamRoute(List.of(new Vector2f(-3000f, 0f), new Vector2f(3000f, 0f)), 200f);

    private MockedConstruction<SlipstreamPainter> painters;

    @BeforeEach
    void mockPainters() {
        painters = Mockito.mockConstruction(SlipstreamPainter.class);
    }

    @AfterEach
    void closePainters() {
        painters.close();
    }

    @Test
    void nothingIsPlannedBeforeAViewHasBeenSeen() {
        AtomicInteger plans = new AtomicInteger();
        SlipstreamSky sky = new SlipstreamSky((view, random) -> {
            plans.incrementAndGet();
            return ROUTE;
        }, PACE, new Random(1));

        advance(sky, 10f);

        assertEquals(0, plans.get());
        assertFalse(isActive(sky));
    }

    @Test
    void aViewSeenFromAfarIsNeverUsedToPlanARoute() {
        AtomicInteger plans = new AtomicInteger();
        SlipstreamSky sky = new SlipstreamSky((view, random) -> {
            plans.incrementAndGet();
            return ROUTE;
        }, PACE, new Random(1));
        sky.renderFromAfar(VIEWPORT, 0f);

        advance(sky, 10f);

        assertEquals(0, plans.get());
        assertFalse(isActive(sky));
    }

    @Test
    void routesArePlannedInTheLastCloseViewWhileTheSkyIsSeenFromAfar() {
        AtomicReference<ViewWindow> planned = new AtomicReference<>();
        SlipstreamSky sky = new SlipstreamSky((view, random) -> {
            planned.set(view);
            return ROUTE;
        }, PACE, new Random(1));
        TreeViewport farViewport = new TreeViewport(500f, 400f, 0.01f, 0f, 0f, 1000f, 800f);
        sky.render(VIEWPORT, 0f);
        sky.renderFromAfar(farViewport, 0f);

        advance(sky, 5.1f);

        assertEquals(ViewWindow.of(VIEWPORT), planned.get());
    }

    @Test
    void aSlipstreamStartsAfterTheFirstWaitAndRestsAfterItEnds() {
        SlipstreamSky sky = new SlipstreamSky((view, random) -> ROUTE, PACE, new Random(1));
        sky.render(VIEWPORT, 0f);

        advance(sky, 4.9f);
        assertFalse(isActive(sky));
        advance(sky, 0.2f);
        assertTrue(isActive(sky));

        advance(sky, 45f);
        assertFalse(isActive(sky));
        advance(sky, 35f);
        assertFalse(isActive(sky));
    }

    @Test
    void aSlowerPaceLaysTheStreamMoreSlowly() {
        SlipstreamSky brisk = new SlipstreamSky((view, random) -> ROUTE, PACE, new Random(1));
        SlipstreamSky slow = new SlipstreamSky((view, random) -> ROUTE, PACE.crossingViewIn(3f), new Random(1));
        brisk.render(VIEWPORT, 0f);
        slow.render(VIEWPORT, 0f);

        advance(brisk, 6f);
        advance(slow, 6f);

        float start = leadInStart();
        float briskLaid = paintedStream(brisk, painters.constructed().get(0)).laidLength() - start;
        float slowLaid = paintedStream(slow, painters.constructed().get(1)).laidLength() - start;
        assertTrue(briskLaid > slowLaid * 2.5f, "brisk " + briskLaid + " slow " + slowLaid);
    }

    @Test
    void theStreamIsLaidAtOnceUpToJustBeforeTheViewSoItsFarEndNeverHoldsUpTheGhosts() {
        SlipstreamSky sky = new SlipstreamSky((view, random) -> ROUTE, PACE, new Random(1));
        sky.render(VIEWPORT, 0f);

        advance(sky, 5.05f);

        float start = leadInStart();
        assertTrue(start > 0f);
        float laid = paintedStream(sky, painters.constructed().get(0)).laidLength();
        assertTrue(laid >= start - ROUTE.width(), "laid " + laid);
        assertFalse(ViewWindow.of(VIEWPORT).contains(ROUTE.pointAt(start).x, ROUTE.pointAt(start).y));
    }

    private boolean isActive(SlipstreamSky sky) {
        return paintedStream(sky, painters.constructed().get(0)) != null;
    }

    private static Slipstream paintedStream(SlipstreamSky sky, SlipstreamPainter painter) {
        clearInvocations(painter);
        sky.renderFromAfar(VIEWPORT, 1f);
        ArgumentCaptor<Slipstream> painted = ArgumentCaptor.forClass(Slipstream.class);
        verify(painter, atMost(1)).paintStream(painted.capture(), any(), anyFloat());
        return painted.getAllValues().isEmpty() ? null : painted.getValue();
    }

    private static float leadInStart() {
        return ROUTE.firstDistanceInside(ViewWindow.of(VIEWPORT).expanded(ROUTE.width() * SlipstreamSky.LEAD_IN_WIDTHS));
    }

    @Test
    void plansAreMadeFromTheLastRenderedView() {
        ViewWindow[] planned = new ViewWindow[1];
        SlipstreamSky sky = new SlipstreamSky((view, random) -> {
            planned[0] = view;
            return null;
        }, PACE, new Random(1));
        sky.render(VIEWPORT, 0f);

        advance(sky, 6f);

        assertEquals(new ViewWindow(-1000f, -800f, 1000f, 800f), planned[0]);
        assertFalse(isActive(sky));
    }

    @Test
    void aFailedPlanIsRetriedSoon() {
        AtomicInteger plans = new AtomicInteger();
        SlipstreamSky sky = new SlipstreamSky((view, random) -> {
            plans.incrementAndGet();
            return null;
        }, PACE, new Random(1));
        sky.render(VIEWPORT, 0f);

        advance(sky, 5.1f + SlipstreamSky.MAX_RETRY_SECONDS);

        assertEquals(2, plans.get());
    }

    private static void advance(SlipstreamSky sky, float seconds) {
        float step = 1f / 30f;
        for (float elapsed = 0f; elapsed < seconds; elapsed += step) {
            sky.advance(step);
        }
    }
}
