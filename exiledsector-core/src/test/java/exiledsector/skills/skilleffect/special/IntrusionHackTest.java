package exiledsector.skills.skilleffect.special;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntrusionHackTest {

    @Test
    void weaponHacksDisableTheShareOfHackableWeaponsPlusOne() {
        assertEquals(4, IntrusionHack.weaponsToDisable(20, 0.15f, 1f));
        assertEquals(7, IntrusionHack.weaponsToDisable(10, 0.3f, 2f));
        assertEquals(4, IntrusionHack.weaponsToDisable(10, 0.25f, 1f));
        assertEquals(1, IntrusionHack.weaponsToDisable(0, 0.15f, 2f));
    }
}
