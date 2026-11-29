package exiledsector.ui.tutorial;

import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.i18n.StyledText;
import exiledsector.ui.ScreenRect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TutorialOverlayTest {

    private static final ScreenRect WINDOW = new ScreenRect(100f, 100f, 50f, 50f);

    private final MemoryStore store = new MemoryStore();
    private final List<String> events = new ArrayList<>();
    private boolean tutorialsShown = true;
    private boolean cameraMoving;
    private TutorialOverlay overlay;

    @BeforeEach
    void setUp() {
        overlay = new TutorialOverlay(new TutorialsSeen(store, () -> tutorialsShown), () -> cameraMoving);
    }

    @Test
    void leavesOutStepsWithoutAFocusSoTheCounterMatchesTheStepsShown() {
        overlay.start(tutorial(1, step("first", () -> WINDOW), step("missing", () -> null), step("last", TutorialFocus.NO_HIGHLIGHT)), null);

        assertEquals(1, overlay.stepNumber());
        assertEquals(2, overlay.stepCount());
        overlay.next();
        assertEquals(2, overlay.stepNumber());
        assertEquals(List.of("enter first", "leave first", "enter last"), events);
    }

    @Test
    void startsNothingWhenEveryStepLacksAFocus() {
        assertFalse(overlay.start(tutorial(1, step("missing", () -> null)), null));
        assertFalse(overlay.isRunning());
    }

    @Test
    void countsAsSeenAsSoonAsItStarts() {
        Tutorial tutorial = tutorial(1, step("only", () -> WINDOW));
        assertTrue(overlay.shouldShow(tutorial));

        overlay.start(tutorial, null);
        overlay.stop();

        assertFalse(overlay.shouldShow(tutorial));
        assertEquals(1, store.versions.get("test"));
    }

    @Test
    void showsAgainAfterAVersionBump() {
        overlay.start(tutorial(1, step("only", () -> WINDOW)), null);
        overlay.stop();

        assertTrue(overlay.shouldShow(tutorial(2, step("only", () -> WINDOW))));
    }

    @Test
    void showTutorialsSettingTurnsOffAutomaticShowing() {
        tutorialsShown = false;

        assertFalse(overlay.shouldShow(tutorial(1, step("only", () -> WINDOW))));
    }

    @Test
    void finishingTheLastStepEndsAndReportsIt() {
        overlay.start(tutorial(1, step("only", () -> WINDOW)), () -> events.add("ended"));

        overlay.next();

        assertFalse(overlay.isRunning());
        assertEquals(List.of("enter only", "leave only", "ended"), events);
    }

    @Test
    void skipEndsFromAnyStep() {
        overlay.start(tutorial(1, step("first", () -> WINDOW), step("second", () -> WINDOW)), () -> events.add("ended"));

        overlay.skip();

        assertFalse(overlay.isRunning());
        assertEquals(List.of("enter first", "leave first", "ended"), events);
    }

    @Test
    void escapeIsSwallowedAndChangesNothing() {
        overlay.start(tutorial(1, step("first", () -> WINDOW), step("second", () -> WINDOW)), null);
        InputEventAPI escape = keyDown(Keyboard.KEY_ESCAPE);

        assertFalse(overlay.passes(escape));

        verify(escape).consume();
        assertTrue(overlay.isRunning());
        assertEquals(1, overlay.stepNumber());
    }

    @Test
    void mouseMovesAndTheTooltipKeyPassThrough() {
        overlay.start(tutorial(1, step("only", () -> WINDOW)), null);
        InputEventAPI move = mock(InputEventAPI.class);
        when(move.isMouseMoveEvent()).thenReturn(true);
        InputEventAPI tooltipKey = keyDown(Keyboard.KEY_F1);

        assertTrue(overlay.passes(move));
        assertTrue(overlay.passes(tooltipKey));
        verify(move, never()).consume();
    }

    @Test
    void clicksOutsideAnActionAreSwallowed() {
        overlay.start(tutorial(1, step("only", () -> WINDOW)), null);
        InputEventAPI press = leftPress(120f, 120f);

        assertFalse(overlay.passes(press));
        verify(press).consume();
    }

    @Test
    void anActionStepLetsItsClickThroughAndEndsWhenDone() {
        ClickAction action = new ClickAction(WINDOW);
        overlay.start(tutorial(1, step("act", () -> WINDOW).withAction(action), step("after", () -> WINDOW)), null);

        assertTrue(action.begun);
        assertTrue(overlay.passes(leftPress(120f, 120f)));
        assertTrue(overlay.passes(leftRelease(120f, 120f)));
        assertFalse(overlay.passes(leftPress(400f, 400f)));

        action.done = true;
        overlay.advance(0.1f);

        assertEquals(2, overlay.stepNumber());
    }

    @Test
    void anActionClickWaitsWhileTheCameraMoves() {
        overlay.start(tutorial(1, step("act", () -> WINDOW).withAction(new ClickAction(WINDOW))), null);
        cameraMoving = true;

        assertFalse(overlay.passes(leftPress(120f, 120f)));
        assertFalse(overlay.pointerReaches(120f, 120f));
    }

    @Test
    void everythingPassesWhenNotRunning() {
        InputEventAPI escape = keyDown(Keyboard.KEY_ESCAPE);

        assertTrue(overlay.passes(escape));
        assertTrue(overlay.pointerReaches(5f, 5f));
        verify(escape, never()).consume();
    }

    @Test
    void theBoxSitsBesideTheWindowAndFallsBackToTheCentre() {
        ScreenRect host = new ScreenRect(0f, 0f, 1280f, 768f);

        ScreenRect beside = TutorialBox.placement(host, new ScreenRect(100f, 300f, 60f, 60f), 400f, 200f);
        ScreenRect leftOfWindow = TutorialBox.placement(host, new ScreenRect(1150f, 300f, 60f, 60f), 400f, 200f);
        ScreenRect centred = TutorialBox.placement(host, ScreenRect.NONE, 400f, 200f);

        assertEquals(160f + TutorialBox.WINDOW_GAP, beside.left());
        assertEquals(1150f - TutorialBox.WINDOW_GAP - 400f, leftOfWindow.left());
        assertEquals(440f, centred.left());
        assertEquals(284f, centred.bottom());
    }

    private Tutorial tutorial(int version, TutorialStep... steps) {
        return new Tutorial("test", version, List.of(steps));
    }

    private TutorialStep step(String name, TutorialFocus focus) {
        return TutorialStep.of(() -> name, () -> List.of(StyledText.of(name)), focus)
                .onEntering(() -> events.add("enter " + name))
                .onLeaving(() -> events.add("leave " + name));
    }

    private static InputEventAPI keyDown(int key) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isKeyDownEvent()).thenReturn(true);
        when(event.isKeyboardEvent()).thenReturn(true);
        when(event.getEventValue()).thenReturn(key);
        return event;
    }

    private static InputEventAPI leftPress(float x, float y) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isLMBDownEvent()).thenReturn(true);
        when(event.isMouseDownEvent()).thenReturn(true);
        when(event.getX()).thenReturn((int) x);
        when(event.getY()).thenReturn((int) y);
        return event;
    }

    private static InputEventAPI leftRelease(float x, float y) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isLMBUpEvent()).thenReturn(true);
        when(event.getX()).thenReturn((int) x);
        when(event.getY()).thenReturn((int) y);
        return event;
    }

    private static final class MemoryStore implements TutorialsSeen.Store {

        private final Map<String, Integer> versions = new HashMap<>();

        @Override
        public int seenVersion(String tutorialId) {
            return versions.getOrDefault(tutorialId, 0);
        }

        @Override
        public void markSeen(String tutorialId, int version) {
            versions.put(tutorialId, version);
        }
    }

    private static final class ClickAction implements TutorialAction {

        private final ScreenRect region;
        private boolean begun;
        private boolean done;

        ClickAction(ScreenRect region) {
            this.region = region;
        }

        @Override
        public void begin() {
            begun = true;
        }

        @Override
        public boolean passesClickAt(float x, float y) {
            return region.contains(x, y);
        }

        @Override
        public boolean isDone() {
            return done;
        }
    }
}
