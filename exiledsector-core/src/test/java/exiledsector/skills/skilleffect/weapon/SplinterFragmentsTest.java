package exiledsector.skills.skilleffect.weapon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SplinterFragmentsTest {

    @Test
    void aSplinterDealsTheExtraDamageTheCritMultiplierAddsToTheBaseDamage() {
        assertEquals(50f, SplinterFragments.damage(200f, 25f), 1e-4f);
        assertEquals(300f, SplinterFragments.damage(200f, 150f), 1e-4f);
    }

    @Test
    void aSplinterNeverDealsNegativeDamage() {
        assertEquals(0f, SplinterFragments.damage(200f, -20f), 1e-4f);
        assertEquals(0f, SplinterFragments.damage(-5f, 50f), 1e-4f);
    }

    @Test
    void aFarTargetSpeedsTheSplinterUpToArriveInTheTravelTime() {
        assertEquals(1000f / SplinterFragments.TRAVEL_SECONDS / 100f, SplinterFragments.speedMult(100f, 1000f), 1e-4f);
        assertEquals(1f, SplinterFragments.speedMult(100f, 100f), 1e-4f);
        assertEquals(1f, SplinterFragments.speedMult(0f, 1000f), 1e-4f);
    }
}
