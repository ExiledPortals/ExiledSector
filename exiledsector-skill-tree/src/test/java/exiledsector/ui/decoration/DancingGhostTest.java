package exiledsector.ui.decoration;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DancingGhostTest {

    private static final float FRAME_SECONDS = 1f / 60f;
    private static final float MAX_FADE_STEP = FRAME_SECONDS / DancingGhost.FADE_SECONDS * 1.5f + 1e-4f;
    private static final RoamVolume VOLUME = new RoamVolume(0f, 0f, 0f, 3000f);

    @Test
    void aGhostFadesInStaysShownFadesOutAndHidesInTurn() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(3L));
        boolean hidden = false;
        boolean shown = false;
        boolean fadedIn = false;
        boolean fadedOut = false;
        float previous = ghost.visibility();
        for (int frame = 0; frame < 60 * 120; frame++) {
            ghost.advance(FRAME_SECONDS);
            float current = ghost.visibility();
            assertTrue(Math.abs(current - previous) <= MAX_FADE_STEP);
            hidden |= current == 0f;
            shown |= current == 1f;
            fadedIn |= current > previous && current < 1f;
            fadedOut |= current < previous && current > 0f;
            previous = current;
        }
        assertTrue(hidden && shown && fadedIn && fadedOut);
    }

    @Test
    void eachFadeRunsAllTheWayInOneDirection() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(8L));
        float previous = ghost.visibility();
        float fadeDirection = 0f;
        for (int frame = 0; frame < 60 * 120; frame++) {
            ghost.advance(FRAME_SECONDS);
            float current = ghost.visibility();
            float step = Math.signum(current - previous);
            if (step != 0f && fadeDirection != 0f) {
                assertEquals(fadeDirection, step);
            }
            if (current == 0f || current == 1f) {
                fadeDirection = 0f;
            } else if (step != 0f) {
                fadeDirection = step;
            }
            previous = current;
        }
    }

    @Test
    void aHiddenGhostStaysPutUntilItReappearsSomewhereElse() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(21L));
        List<float[]> hiddenPositions = new ArrayList<>();
        int relocations = 0;
        for (int frame = 0; frame < 60 * 300; frame++) {
            ghost.advance(FRAME_SECONDS);
            if (ghost.visibility() == 0f) {
                hiddenPositions.add(new float[]{ghost.positionX(), ghost.positionY()});
            } else if (!hiddenPositions.isEmpty()) {
                float[] hiddenAt = hiddenPositions.get(0);
                for (float[] position : hiddenPositions.subList(0, hiddenPositions.size() - 1)) {
                    assertEquals(hiddenAt[0], position[0]);
                    assertEquals(hiddenAt[1], position[1]);
                }
                assertTrue(ghost.positionX() != hiddenAt[0] || ghost.positionY() != hiddenAt[1]);
                relocations++;
                hiddenPositions.clear();
            }
        }
        assertTrue(relocations > 0);
    }

    @Test
    void ghostsDartAroundWithoutStrayingFarFromTheirVolume() {
        float turningMargin = DancingGhost.MAX_SPEED * DancingGhost.MAX_SPEED / DancingGhost.ACCELERATION;
        Random random = new Random(13L);
        for (DancingGhost ghost : MelodicGhostDance.ghostsIn(VOLUME, random)) {
            float travelled = 0f;
            for (int frame = 0; frame < 60 * 120; frame++) {
                float fromX = ghost.positionX();
                float fromY = ghost.positionY();
                ghost.advance(FRAME_SECONDS);
                if (ghost.visibility() > 0f) {
                    travelled += (float) Math.hypot(ghost.positionX() - fromX, ghost.positionY() - fromY);
                }
                assertTrue(Math.hypot(ghost.positionX(), ghost.positionY()) <= VOLUME.outerRadius() + turningMargin);
            }
            assertTrue(travelled > 0f);
        }
    }
}
