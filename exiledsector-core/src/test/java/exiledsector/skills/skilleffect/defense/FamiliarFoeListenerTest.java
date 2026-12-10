package exiledsector.skills.skilleffect.defense;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FamiliarFoeListenerTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void eachLandedHitReducesDamageUpToTheCap() {
        assertEquals(0f, FamiliarFoeListener.reductionAfterHits(0, 0.5f), EPSILON);
        assertEquals(6f, FamiliarFoeListener.reductionAfterHits(12, 0.5f), EPSILON);
        assertEquals(19.5f, FamiliarFoeListener.reductionAfterHits(39, 0.5f), EPSILON);
        assertEquals(20f, FamiliarFoeListener.reductionAfterHits(40, 0.5f), EPSILON);
        assertEquals(20f, FamiliarFoeListener.reductionAfterHits(100, 0.5f), EPSILON);
    }

    @Test
    void aBeamCountsOncePerInterval() {
        assertTrue(FamiliarFoeListener.beamCountDue(null, 3f));
        assertFalse(FamiliarFoeListener.beamCountDue(3f, 3.5f));
        assertTrue(FamiliarFoeListener.beamCountDue(3f, 3f + FamiliarFoeListener.BEAM_COUNT_SECONDS));
    }
}
