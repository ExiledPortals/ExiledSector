package exiledsector.skills.skilleffect.onhit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HexTest {

    private static final float EPSILON = 1e-4f;

    @Test
    void theHexDealsItsShareOfTheMissileDamage() {
        assertEquals(300f, HexedWarheadsListener.hexDamage(1000f, 30f), EPSILON);
        assertEquals(0f, HexedWarheadsListener.hexDamage(1000f, -30f), EPSILON);
    }

    @Test
    void aPoolDrainsEvenlyOverItsDurationAndStopsWhenEmpty() {
        Hex.Pool pool = new Hex.Pool();
        pool.add(700f, 7f);

        assertEquals(100f, pool.take(1f), EPSILON);
        assertEquals(600f, pool.pending(), EPSILON);
        assertEquals(600f, pool.take(10f), EPSILON);
        assertEquals(0f, pool.pending(), EPSILON);
        assertEquals(0f, pool.take(1f), EPSILON);
    }

    @Test
    void stackedHexesDrainFaster() {
        Hex.Pool pool = new Hex.Pool();
        pool.add(700f, 7f);
        pool.add(350f, 7f);

        assertEquals(150f, pool.take(1f), EPSILON);
    }
}
