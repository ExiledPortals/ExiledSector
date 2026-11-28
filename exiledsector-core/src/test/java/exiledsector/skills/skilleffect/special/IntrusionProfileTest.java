package exiledsector.skills.skilleffect.special;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntrusionProfileTest {

    @Test
    void theMakeshiftCyberwarfareSuiteHacksAtTheReducedStrengthOfCyberwarfareProtocols() {
        IntrusionProfile full = IntrusionProfile.CYBERWARFARE_PROTOCOLS;
        IntrusionProfile reduced = IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE;

        assertEquals(full.weaponShare() / 2f, reduced.weaponShare(), 1e-6f);
        assertEquals(0.5f, reduced.engineFlameoutShare(), 1e-6f);
        assertEquals(full.defenseOverloadSeconds() / 2f, reduced.defenseOverloadSeconds(), 1e-6f);
        assertEquals(full.systemOverloadSeconds() / 2f, reduced.systemOverloadSeconds(), 1e-6f);
        assertEquals(full.systemLockoutSeconds() / 2f, reduced.systemLockoutSeconds(), 1e-6f);
    }

    @Test
    void onlyCyberwarfareProtocolsRemembersIceOnTheCaptain() {
        assertTrue(IntrusionProfile.CYBERWARFARE_PROTOCOLS.remembersIce());
        assertFalse(IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE.remembersIce());
    }
}
