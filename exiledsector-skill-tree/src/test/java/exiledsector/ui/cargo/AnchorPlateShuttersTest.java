package exiledsector.ui.cargo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnchorPlateShuttersTest {

    private static final float START = 30f;
    private static final int SWEEP_STEPS = 1000;
    private static final float SWEEP_STEP = 1f / SWEEP_STEPS;

    private static float closedGap() {
        float closedGap = START;
        for (int step = 0; step < SWEEP_STEPS; step++) {
            closedGap = Math.min(closedGap, AnchorIconFx.plateGap(step * SWEEP_STEP, START));
        }
        return closedGap;
    }

    @Test
    void onlyTheTaniaAnchorUsesPlateShutters() {
        assertEquals(AnchorLook.Style.PLATE_SHUTTERS, new AnchorLook("navarchy_of_tania").style());
        assertEquals(AnchorLook.Style.LOCK_ON, new AnchorLook("hegemony").style());
        assertEquals(AnchorLook.Style.LOCK_ON, new AnchorLook(null).style());
    }

    @Test
    void thePlatesSlideShutStayClosedUntilTheApertureOpensThenPart() {
        float closedGap = closedGap();
        assertEquals(START, AnchorIconFx.plateGap(0f, START), 1e-4f);
        assertTrue(closedGap < START);

        boolean shut = false;
        float fadedOut = -1f;
        for (int step = 0; step < SWEEP_STEPS && fadedOut < 0f; step++) {
            float cycle = step * SWEEP_STEP;
            if (AnchorIconFx.lockTravel(cycle) >= 1f && AnchorIconFx.openness(cycle) == 0f) {
                assertEquals(closedGap, AnchorIconFx.plateGap(cycle, START), 1e-4f, "shut until the aperture opens, at " + cycle);
                shut = true;
            }
            if (shut && AnchorIconFx.plateAlpha(cycle) == 0f) {
                fadedOut = cycle;
            }
        }
        assertTrue(fadedOut > 0f);
        assertEquals(START, AnchorIconFx.plateGap(fadedOut, START), 1e-4f, "fully parted once faded out");
    }

    @Test
    void thePlatesFadeOutBeforeTheApertureClosesAndTheSeamGlowsOnlyWhileShut() {
        float closedGap = closedGap();
        assertEquals(0f, AnchorIconFx.plateAlpha(0f));

        boolean seamLit = false;
        boolean seamDimmed = false;
        for (int step = 0; step < SWEEP_STEPS; step++) {
            float cycle = step * SWEEP_STEP;
            if (AnchorIconFx.openness(cycle + SWEEP_STEP) < AnchorIconFx.openness(cycle)) {
                assertEquals(0f, AnchorIconFx.plateAlpha(cycle), "faded before the aperture closes, at " + cycle);
            }
            float glow = AnchorIconFx.seamGlow(cycle);
            if (glow > 0f) {
                assertEquals(closedGap, AnchorIconFx.plateGap(cycle, START), 1e-4f, "the seam glows only while shut, at " + cycle);
                assertTrue(AnchorIconFx.plateAlpha(cycle) > 0.99f);
                seamLit |= glow >= 1f;
                seamDimmed |= glow < 1f;
            }
        }
        assertTrue(seamLit && seamDimmed, "the seam blinks while shut");
    }
}
