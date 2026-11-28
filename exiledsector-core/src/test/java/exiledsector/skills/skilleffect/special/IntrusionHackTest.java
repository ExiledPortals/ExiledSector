package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IntrusionHackTest {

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

    @Test
    void reducedCyberwarfareCooldownShortensEverySuiteDownToItsFloor() {
        assertEquals(1f, IntrusionCycle.reducedCooldownShare(0f), 1e-6f);
        assertEquals(0.8f, IntrusionCycle.reducedCooldownShare(20f), 1e-6f);
        assertEquals(IntrusionCycle.MIN_COOLDOWN_SHARE, IntrusionCycle.reducedCooldownShare(150f), 1e-6f);
    }

    @Test
    void weaponHacksDisableTheShareOfHackableWeaponsPlusOne() {
        assertEquals(4, IntrusionHack.weaponsToDisable(20, IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE.weaponShare(), 1f));
        assertEquals(7, IntrusionHack.weaponsToDisable(20, IntrusionProfile.CYBERWARFARE_PROTOCOLS.weaponShare(), 1f));
        assertEquals(1, IntrusionHack.weaponsToDisable(0, IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE.weaponShare(), 2f));
    }

    @Test
    void effectivenessComparesEcmRatingsAndStaysWithinItsClamp() {
        assertEquals(1f, IntrusionHack.effectiveness(10f, 10f, 1f), 1e-6f);
        assertEquals(1.5f, IntrusionHack.effectiveness(15f, 10f, 1f), 1e-6f);
        assertEquals(IntrusionHack.MAX_EFFECTIVENESS, IntrusionHack.effectiveness(100f, 10f, 1f), 1e-6f);
        assertEquals(IntrusionHack.MIN_EFFECTIVENESS, IntrusionHack.effectiveness(1f, 100f, 1f), 1e-6f);
        assertEquals(0.5f, IntrusionHack.effectiveness(10f, 10f, 0.5f), 1e-6f);
    }

    @Test
    void civilianSubsystemsAndSensorDModsWeakenAShipsRating() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod(HullMods.CIVGRADE)).thenReturn(true);
        when(variant.getHullMods()).thenReturn(List.of(HullMods.CIVGRADE, HullMods.GLITCHED_SENSORS));

        assertEquals(4f, IntrusionHack.subsystemPenalty(variant), 1e-6f);

        when(variant.hasHullMod(HullMods.MILITARIZED_SUBSYSTEMS)).thenReturn(true);
        assertEquals(1f, IntrusionHack.subsystemPenalty(variant), 1e-6f);
    }
}
