package exiledsector.skills.skilleffect.special;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntrusionHackTest {

    @Test
    void weaponHacksDisableTheShareOfHackableWeaponsPlusOne() {
        assertEquals(4, IntrusionHack.weaponsToDisable(20, IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE.weaponShare(), 1f));
        assertEquals(7, IntrusionHack.weaponsToDisable(20, IntrusionProfile.CYBERWARFARE_PROTOCOLS.weaponShare(), 1f));
        assertEquals(1, IntrusionHack.weaponsToDisable(0, IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE.weaponShare(), 2f));
    }
}
