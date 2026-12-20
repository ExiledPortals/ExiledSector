package exiledsector.harness;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatchBattleStepTest {

    private static final float UNZOOMED_WIDTH = 1600f;
    private static final float UNZOOMED_HEIGHT = 900f;
    private static final WatchBattleStep.Framing WIDE_LIMITS = new WatchBattleStep.Framing(0.5f, 10f, 0f, 1f);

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
        assertThrows(IllegalArgumentException.class, () -> new WatchBattleStep(3f, 2f, 0f, 1f));
        assertThrows(IllegalArgumentException.class, () -> new WatchBattleStep(-1f, WatchBattleStep.ENGINE_ZOOM_LIMIT, 0f, 1f));
    }
}
