package exiledsector.skills.skilleffect.onhit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FocalLensListenerTest {

    @Test
    void burstDealsTheShareOfTheMissileDamage() {
        assertEquals(500f, FocalLensListener.burstDamage(2000f, 25f), 1e-4f);
        assertEquals(0f, FocalLensListener.burstDamage(2000f, -10f), 1e-4f);
    }
}
