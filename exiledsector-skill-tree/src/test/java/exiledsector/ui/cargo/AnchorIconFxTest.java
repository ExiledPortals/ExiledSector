package exiledsector.ui.cargo;

import exiledsector.Easing;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnchorIconFxTest {

    private static final int SWEEP_STEPS = 1000;
    private static final float SWEEP_STEP = 1f / SWEEP_STEPS;

    private static float firstCycleWhere(Predicate<Float> condition) {
        for (int step = 0; step < SWEEP_STEPS; step++) {
            float cycle = step * SWEEP_STEP;
            if (condition.test(cycle)) {
                return cycle;
            }
        }
        throw new AssertionError("never reached in a cycle");
    }

    @Test
    void theCycleWrapsEverySixSecondsAndStaysInTheUnitRange() {
        assertEquals(0.5f, Easing.cycle(3f, AnchorIconFx.CYCLE_SECONDS), 1e-5f);
        assertEquals(Easing.cycle(1f, AnchorIconFx.CYCLE_SECONDS), Easing.cycle(1f + AnchorIconFx.CYCLE_SECONDS, AnchorIconFx.CYCLE_SECONDS), 1e-4f);
        float negative = Easing.cycle(-1f, AnchorIconFx.CYCLE_SECONDS);
        assertTrue(negative >= 0f && negative < 1f);
    }

    @Test
    void theChevronsConvergeBlinkAndFadeBeforeTheApertureCloses() {
        assertEquals(0f, AnchorIconFx.lockAlpha(0f));
        float convergedAt = firstCycleWhere(cycle -> AnchorIconFx.lockTravel(cycle) >= 1f);
        assertTrue(AnchorIconFx.lockAlpha(convergedAt) > 0.99f, "lit once converged");
        assertEquals(0f, AnchorIconFx.openness(convergedAt), "converged before the aperture opens");

        int relights = 0;
        boolean wasLit = true;
        for (float cycle = convergedAt; cycle < 1f && AnchorIconFx.openness(cycle) == 0f; cycle += SWEEP_STEP) {
            boolean lit = AnchorIconFx.lockAlpha(cycle) > 0.99f;
            relights += lit && !wasLit ? 1 : 0;
            wasLit = lit;
        }
        assertTrue(relights >= 1, "blinks before the aperture opens");
        for (int step = 0; step < SWEEP_STEPS; step++) {
            float cycle = step * SWEEP_STEP;
            if (AnchorIconFx.openness(cycle + SWEEP_STEP) < AnchorIconFx.openness(cycle)) {
                assertEquals(0f, AnchorIconFx.lockAlpha(cycle), "faded before the aperture closes, at " + cycle);
            }
        }
    }

    @Test
    void theApertureOpensAfterTheLockAndClosesBeforeTheCycleEnds() {
        assertEquals(0f, AnchorIconFx.openness(0.2f));
        assertEquals(1f, AnchorIconFx.openness(0.5f), 1e-5f);
        assertEquals(0f, AnchorIconFx.openness(0.9f));
        for (float cycle = 0f; cycle < 1f; cycle += 0.005f) {
            for (int ring = 0; ring < 3; ring++) {
                float progress = AnchorIconFx.infallProgress(cycle, ring);
                boolean visible = progress > 0f && progress < 1f && Math.sin(progress * Math.PI) > 0.1;
                if (visible) {
                    assertTrue(AnchorIconFx.openness(cycle) > 0f, "ring " + ring + " falls only into an open aperture, at " + cycle);
                }
            }
        }
    }

    @Test
    void theLightsReachTheCrestJustBeforeTheNextLockAndRestWhenIdle() {
        float fullyOpen = firstCycleWhere(cycle -> AnchorIconFx.openness(cycle) >= 1f);
        float arrival = fullyOpen;
        for (int step = 0; step < SWEEP_STEPS; step++) {
            float cycle = step * SWEEP_STEP;
            if (AnchorIconFx.badgeFlash(AnchorIconFx.wave(cycle)) > AnchorIconFx.badgeFlash(AnchorIconFx.wave(arrival))) {
                arrival = cycle;
            }
        }
        assertTrue(AnchorIconFx.badgeFlash(AnchorIconFx.wave(arrival)) > 0.99f);
        assertTrue(arrival > fullyOpen, "the crest lights after the aperture cycle");
        assertEquals(0f, AnchorIconFx.openness(arrival));
        assertEquals(0f, AnchorIconFx.lockAlpha(arrival));
        assertTrue(AnchorIconFx.badgeFlash(AnchorIconFx.wave(fullyOpen)) < 0.01f);
        for (float distance = 0f; distance <= 2f; distance += 0.1f) {
            assertEquals(0f, IconFxKit.lightLevel(distance, IconFxKit.IDLE_WAVE), 1e-6f);
        }
        assertEquals(1f, IconFxKit.lightLevel(0.7f, 0.7f), 1e-6f);
    }

    @Test
    void bothLightPathsRunFromTheTopLeftCornerToTheCrestCorner() {
        for (int path = 0; path < 2; path++) {
            assertArrayEquals(new float[]{-IconFxKit.FRAME_HALF, -IconFxKit.FRAME_HALF}, framePoint(path, 0f), 1e-4f);
            assertArrayEquals(new float[]{IconFxKit.FRAME_HALF, IconFxKit.FRAME_HALF}, framePoint(path, 1.9999f), 1e-2f);
        }
        assertArrayEquals(new float[]{IconFxKit.FRAME_HALF, -IconFxKit.FRAME_HALF}, framePoint(0, 1f), 1e-4f);
        assertArrayEquals(new float[]{-IconFxKit.FRAME_HALF, IconFxKit.FRAME_HALF}, framePoint(1, 1f), 1e-4f);
        assertArrayEquals(new float[]{0f, -IconFxKit.FRAME_HALF}, framePoint(0, 0.5f), 1e-4f);
        assertArrayEquals(new float[]{-IconFxKit.FRAME_HALF, 0f}, framePoint(1, 0.5f), 1e-4f);
    }

    private static float[] framePoint(int path, float distance) {
        return new float[]{IconFxKit.frameX(path, distance), IconFxKit.frameY(path, distance)};
    }

    @Test
    void theChevronsStartInsideTheTunnelAndItFadesAtBothEnds() {
        for (float inset : new float[]{CargoIconFx.ICON_INSET, 1f}) {
            float reach = AnchorIconFx.tunnelReach(inset);
            assertTrue(reach > 0f);
            assertTrue(AnchorIconFx.lockStartDistance(reach) < reach, "chevrons start inside the tunnel");
        }
        assertEquals(0f, AnchorIconFx.tunnelFade(0f));
        assertEquals(0f, AnchorIconFx.tunnelFade(1f));
        float brightest = 0f;
        for (int step = 0; step < SWEEP_STEPS; step++) {
            brightest = Math.max(brightest, AnchorIconFx.tunnelFade(step * SWEEP_STEP));
        }
        assertTrue(brightest > 0.99f);
    }

    @Test
    void anAnchorWithoutACrestHasNoCrestPath() {
        assertNull(AnchorIconFx.crestPath(null));
    }
}
