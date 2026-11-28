package exiledsector.skills.skilleffect.defense;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FamiliarFoeListenerTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void eachLandedHitReducesDamageUpToTheCap() {
        assertEquals(0f, FamiliarFoeListener.reductionAfterHits(0, 1f), EPSILON);
        assertEquals(12f, FamiliarFoeListener.reductionAfterHits(12, 1f), EPSILON);
        assertEquals(FamiliarFoeListener.MAX_REDUCTION_PERCENT, FamiliarFoeListener.reductionAfterHits(100, 1f), EPSILON);
    }

    @Test
    void aBeamCountsOncePerInterval() {
        assertTrue(FamiliarFoeListener.beamCountDue(null, 3f));
        assertFalse(FamiliarFoeListener.beamCountDue(3f, 3.5f));
        assertTrue(FamiliarFoeListener.beamCountDue(3f, 3f + FamiliarFoeListener.BEAM_COUNT_SECONDS));
    }
}
