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

class IntrusionStrengthTest {

    @Test
    void effectivenessComparesEcmRatingsAndStaysWithinItsClamp() {
        assertEquals(1f, IntrusionStrength.effectiveness(10f, 10f, 1f), 1e-6f);
        assertEquals(1.5f, IntrusionStrength.effectiveness(15f, 10f, 1f), 1e-6f);
        assertEquals(IntrusionStrength.MAX_EFFECTIVENESS, IntrusionStrength.effectiveness(100f, 10f, 1f), 1e-6f);
        assertEquals(IntrusionStrength.MIN_EFFECTIVENESS, IntrusionStrength.effectiveness(1f, 100f, 1f), 1e-6f);
        assertEquals(0.5f, IntrusionStrength.effectiveness(10f, 10f, 0.5f), 1e-6f);
    }

    @Test
    void civilianSubsystemsAndSensorDModsWeakenAShipsRating() {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getHullMods()).thenReturn(List.of(HullMods.CIVGRADE, HullMods.GLITCHED_SENSORS));
        float sensorDModOnly = IntrusionStrength.subsystemPenalty(variant);

        when(variant.hasHullMod(HullMods.CIVGRADE)).thenReturn(true);
        float civilian = IntrusionStrength.subsystemPenalty(variant);

        when(variant.hasHullMod(HullMods.MILITARIZED_SUBSYSTEMS)).thenReturn(true);
        assertEquals(1f, sensorDModOnly, 1e-6f);
        assertTrue(civilian > sensorDModOnly);
        assertEquals(sensorDModOnly, IntrusionStrength.subsystemPenalty(variant), 1e-6f);
    }

    @Test
    void weakAndStrongHacksSitAtEitherEndOfTheNormalBand() {
        assertTrue(IntrusionStrength.isWeak(IntrusionStrength.MIN_EFFECTIVENESS));
        assertFalse(IntrusionStrength.isWeak(1f));
        assertFalse(IntrusionStrength.isStrong(1f));
        assertTrue(IntrusionStrength.isStrong(IntrusionStrength.MAX_EFFECTIVENESS));
    }
}
