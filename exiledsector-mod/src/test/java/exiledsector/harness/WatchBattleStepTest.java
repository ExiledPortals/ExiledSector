package exiledsector.harness;

import com.fs.starfarer.api.input.InputEventAPI;
import org.junit.jupiter.api.Test;
import org.lwjgl.input.Keyboard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WatchBattleStepTest {

    private static final float UNZOOMED_WIDTH = 1600f;
    private static final float UNZOOMED_HEIGHT = 900f;
    private static final WatchBattleStep.Framing WIDE_LIMITS = new WatchBattleStep.Framing(0.5f, 10f, 0f, 1f);

    private static InputEventAPI key(int keyCode, boolean pressed) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isKeyDownEvent()).thenReturn(pressed);
        when(event.isKeyUpEvent()).thenReturn(!pressed);
        when(event.getEventValue()).thenReturn(keyCode);
        return event;
    }

    private static InputEventAPI leftButton(boolean pressed) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isLMBEvent()).thenReturn(true);
        when(event.isMouseDownEvent()).thenReturn(pressed);
        when(event.isMouseUpEvent()).thenReturn(!pressed);
        return event;
    }

    private static InputEventAPI mouseMove(int deltaX, int deltaY) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isMouseMoveEvent()).thenReturn(true);
        when(event.getDX()).thenReturn(deltaX);
        when(event.getDY()).thenReturn(deltaY);
        return event;
    }

    private static InputEventAPI wheel(int value) {
        InputEventAPI event = mock(InputEventAPI.class);
        when(event.isMouseScrollEvent()).thenReturn(true);
        when(event.getEventValue()).thenReturn(value);
        return event;
    }

    @Test
    void theWheelZoomsInAndOutByOneStepPerNotchWithinTheLimits() {
        assertEquals(2f / WatchBattleStep.ZOOM_STEP_PER_NOTCH, WatchBattleStep.zoomed(2f, 1, 0.5f, 4f), 0.001f);
        assertEquals(2f * WatchBattleStep.ZOOM_STEP_PER_NOTCH * WatchBattleStep.ZOOM_STEP_PER_NOTCH, WatchBattleStep.zoomed(2f, -2, 0.5f, 4f), 0.001f);
        assertEquals(4f, WatchBattleStep.zoomed(3.9f, -3, 0.5f, 4f), 0.001f);
        assertEquals(0.5f, WatchBattleStep.zoomed(0.6f, 5, 0.5f, 4f), 0.001f);
    }

    @Test
    void aDragMovesTheWorldWithTheCursorAndKeysPanByAShareOfTheView() {
        assertEquals(800f, WatchBattleStep.dragged(1000f, 100, 2f), 0.001f);
        assertEquals(1200f, WatchBattleStep.dragged(1000f, -100, 2f), 0.001f);

        float onePanSecond = 3200f * WatchBattleStep.KEY_PAN_SCREENS_PER_SECOND;
        assertEquals(onePanSecond, WatchBattleStep.keyPanned(0f, false, true, 3200f, 1f), 0.001f);
        assertEquals(-onePanSecond / 2f, WatchBattleStep.keyPanned(0f, true, false, 3200f, 0.5f), 0.001f);
        assertEquals(0f, WatchBattleStep.keyPanned(0f, true, true, 3200f, 1f), 0.001f);
    }

    @Test
    void aDragTakesTheCameraOverOnlyOnceTheCursorMovesAndConsumesOnlyItsEvents() {
        WatchBattleStep.CameraInput cameraInput = new WatchBattleStep.CameraInput();
        InputEventAPI press = leftButton(true);
        InputEventAPI strayMove = mouseMove(5, 5);
        InputEventAPI unrelatedKey = key(Keyboard.KEY_Q, true);

        cameraInput.read(List.of(strayMove, unrelatedKey));
        cameraInput.read(List.of(press));

        assertFalse(cameraInput.manualMode());
        verify(strayMove, never()).consume();
        verify(unrelatedKey, never()).consume();
        verify(press).consume();

        InputEventAPI drag = mouseMove(30, -10);
        cameraInput.read(List.of(drag));

        assertTrue(cameraInput.manualMode());
        verify(drag).consume();
        assertEquals(1000f - 60f, cameraInput.pannedX(1000f, 2f, 3200f, 0f), 0.001f);
        assertEquals(20f, cameraInput.pannedY(0f, 2f, 1800f, 0f), 0.001f);

        cameraInput.read(List.of(leftButton(false), mouseMove(40, 40)));

        assertEquals(1000f, cameraInput.pannedX(1000f, 2f, 3200f, 0f), 0.001f);
    }

    @Test
    void heldPanKeysAndTheWheelTakeTheCameraOverAndHomeGivesItBack() {
        WatchBattleStep.CameraInput cameraInput = new WatchBattleStep.CameraInput();

        cameraInput.read(List.of(key(Keyboard.KEY_RIGHT, true), key(Keyboard.KEY_W, true)));

        assertTrue(cameraInput.manualMode());
        float panned = 3200f * WatchBattleStep.KEY_PAN_SCREENS_PER_SECOND;
        assertEquals(panned, cameraInput.pannedX(0f, 1f, 3200f, 1f), 0.001f);
        cameraInput.read(List.of());
        assertEquals(panned, cameraInput.pannedX(0f, 1f, 3200f, 1f), 0.001f);

        cameraInput.read(List.of(key(Keyboard.KEY_RIGHT, false), key(Keyboard.KEY_W, false), key(WatchBattleStep.AUTO_FRAMING_KEY, true)));

        assertFalse(cameraInput.manualMode());
        assertEquals(0f, cameraInput.pannedX(0f, 1f, 3200f, 1f), 0.001f);

        cameraInput.read(List.of(wheel(-120)));

        assertTrue(cameraInput.manualMode());
        assertEquals(2f * WatchBattleStep.ZOOM_STEP_PER_NOTCH, cameraInput.zoomedBy(2f, WIDE_LIMITS), 0.001f);
        cameraInput.read(List.of());
        assertEquals(2f, cameraInput.zoomedBy(2f, WIDE_LIMITS), 0.001f);
    }

    @Test
    void consumedEventsAreLeftAlone() {
        WatchBattleStep.CameraInput cameraInput = new WatchBattleStep.CameraInput();
        InputEventAPI consumedWheel = wheel(120);
        when(consumedWheel.isConsumed()).thenReturn(true);

        cameraInput.read(List.of(consumedWheel));

        assertFalse(cameraInput.manualMode());
        verify(consumedWheel, never()).consume();
    }

    private static WatchBattleStep.BattleFrame frameOf(float[]... shipsAsXYRadius) {
        WatchBattleStep.BattleFrame battleFrame = new WatchBattleStep.BattleFrame();
        for (float[] ship : shipsAsXYRadius) {
            battleFrame.include(ship[0], ship[1], ship[2]);
        }
        return battleFrame;
    }

    @Test
    void theFrameIsCentredOnTheBoxAroundEveryShipsCollisionCircle() {
        WatchBattleStep.BattleFrame battleFrame = frameOf(new float[]{-1000f, 200f, 100f}, new float[]{3000f, -400f, 300f}, new float[]{500f, 1000f, 50f});

        assertEquals(1100f, battleFrame.centerX(), 0.001f);
        assertEquals(175f, battleFrame.centerY(), 0.001f);
        assertEquals(3, battleFrame.shipCount());
    }

    @Test
    void aWideBattleIsFittedByItsWidthAndATallOneByItsHeightForTheScreensAspectRatio() {
        WatchBattleStep.BattleFrame wide = frameOf(new float[]{0f, 0f, 0f}, new float[]{3200f, 900f, 0f});
        WatchBattleStep.BattleFrame tall = frameOf(new float[]{0f, 0f, 0f}, new float[]{1600f, 2700f, 0f});

        assertEquals(2f, wide.zoomToFit(WIDE_LIMITS, UNZOOMED_WIDTH, UNZOOMED_HEIGHT), 0.001f);
        assertEquals(3f, tall.zoomToFit(WIDE_LIMITS, UNZOOMED_WIDTH, UNZOOMED_HEIGHT), 0.001f);
    }

    @Test
    void theMarginIsKeptFreeOnEverySide() {
        WatchBattleStep.BattleFrame battleFrame = frameOf(new float[]{0f, 0f, 0f}, new float[]{2400f, 0f, 0f});
        WatchBattleStep.Framing withMargin = new WatchBattleStep.Framing(0.5f, 10f, 400f, 1f);

        assertEquals(2f, battleFrame.zoomToFit(withMargin, UNZOOMED_WIDTH, UNZOOMED_HEIGHT), 0.001f);
    }

    @Test
    void theZoomStaysBetweenTheLowestAndTheWidestZoom() {
        WatchBattleStep.Framing limits = new WatchBattleStep.Framing(1f, 2f, 0f, 1f);
        WatchBattleStep.BattleFrame oneShip = frameOf(new float[]{500f, 500f, 50f});
        WatchBattleStep.BattleFrame spreadOut = frameOf(new float[]{-20000f, 0f, 100f}, new float[]{20000f, 0f, 100f});

        assertEquals(1f, oneShip.zoomToFit(limits, UNZOOMED_WIDTH, UNZOOMED_HEIGHT), 0.001f);
        assertEquals(2f, spreadOut.zoomToFit(limits, UNZOOMED_WIDTH, UNZOOMED_HEIGHT), 0.001f);
    }

    @Test
    void clearingTheFrameForgetsTheLastFramesShips() {
        WatchBattleStep.BattleFrame battleFrame = frameOf(new float[]{-5000f, 0f, 100f});
        battleFrame.clear();
        assertTrue(battleFrame.isEmpty());

        battleFrame.include(100f, 200f, 10f);

        assertFalse(battleFrame.isEmpty());
        assertEquals(100f, battleFrame.centerX(), 0.001f);
        assertEquals(200f, battleFrame.centerY(), 0.001f);
    }

    @Test
    void theCameraEasesTowardItsTargetWithoutOvershootingAndSnapsWithoutEasing() {
        float afterOneEaseTime = WatchBattleStep.eased(0f, 100f, 1f, 1f);

        assertEquals(100f * (1f - (float) Math.exp(-1d)), afterOneEaseTime, 0.001f);
        assertEquals(0f, WatchBattleStep.eased(0f, 100f, 0f, 1f), 0.001f);
        assertTrue(WatchBattleStep.eased(0f, 100f, 60f, 1f) <= 100f);
        assertEquals(100f, WatchBattleStep.eased(0f, 100f, 0.1f, 0f), 0.001f);
    }

    @Test
    void aLowestZoomAboveTheWidestIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new WatchBattleStep(3f, 2f, 0f, 1f, true));
        assertThrows(IllegalArgumentException.class, () -> new WatchBattleStep(-1f, WatchBattleStep.ENGINE_ZOOM_LIMIT, 0f, 1f, false));
    }
}
