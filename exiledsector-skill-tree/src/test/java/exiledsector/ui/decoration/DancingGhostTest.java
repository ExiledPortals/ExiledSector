package exiledsector.ui.decoration;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DancingGhostTest {

    private static final float FRAME_SECONDS = 1f / 60f;
    private static final RoamVolume VOLUME = new RoamVolume(0f, 0f, 0f, 3000f);

    @Test
    void aGhostFadesInStaysShownFadesOutAndHidesInTurn() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(3L));
        Set<DancingGhost.Phase> seen = EnumSet.noneOf(DancingGhost.Phase.class);
        DancingGhost.Phase previous = ghost.phase();
        for (int frame = 0; frame < 60 * 120; frame++) {
            ghost.advance(FRAME_SECONDS);
            DancingGhost.Phase current = ghost.phase();
            if (current != previous) {
                assertEquals(next(previous), current);
                previous = current;
            }
            seen.add(current);
        }
        assertEquals(EnumSet.allOf(DancingGhost.Phase.class), seen);
    }

    @Test
    void visibilityRisesWhileFadingInAndIsZeroWhileHidden() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(8L));
        float lastFadeInVisibility = -1f;
        for (int frame = 0; frame < 60 * 120; frame++) {
            ghost.advance(FRAME_SECONDS);
            switch (ghost.phase()) {
                case HIDDEN -> assertEquals(0f, ghost.visibility());
                case SHOWN -> assertEquals(1f, ghost.visibility());
                case FADING_IN -> {
                    assertTrue(ghost.visibility() >= lastFadeInVisibility);
                    lastFadeInVisibility = ghost.visibility();
                }
                case FADING_OUT -> lastFadeInVisibility = -1f;
            }
        }
    }

    @Test
    void aHiddenGhostStaysPutUntilItReappearsSomewhereElse() {
        DancingGhost ghost = new DancingGhost(VOLUME, new Random(21L));
        float hiddenX = Float.NaN;
        float hiddenY = Float.NaN;
        int relocations = 0;
        for (int frame = 0; frame < 60 * 300; frame++) {
            DancingGhost.Phase before = ghost.phase();
            ghost.advance(FRAME_SECONDS);
            if (ghost.phase() == DancingGhost.Phase.HIDDEN) {
                if (before != DancingGhost.Phase.HIDDEN) {
                    hiddenX = ghost.positionX();
                    hiddenY = ghost.positionY();
                }
                assertEquals(hiddenX, ghost.positionX());
                assertEquals(hiddenY, ghost.positionY());
            } else if (before == DancingGhost.Phase.HIDDEN && !Float.isNaN(hiddenX)) {
                assertTrue(ghost.positionX() != hiddenX || ghost.positionY() != hiddenY);
                relocations++;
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
                if (ghost.phase() != DancingGhost.Phase.HIDDEN) {
                    travelled += (float) Math.hypot(ghost.positionX() - fromX, ghost.positionY() - fromY);
                }
                assertTrue(Math.hypot(ghost.positionX(), ghost.positionY()) <= VOLUME.outerRadius() + turningMargin);
            }
            assertTrue(travelled > 0f);
        }
    }

    private static DancingGhost.Phase next(DancingGhost.Phase phase) {
        DancingGhost.Phase[] phases = DancingGhost.Phase.values();
        return phases[(phase.ordinal() + 1) % phases.length];
    }
}
