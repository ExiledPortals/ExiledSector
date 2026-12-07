package exiledsector.ui.socket;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WormholeButtonFxTest {

    @Test
    void theGlowOutlineFollowsTheButtonsCutCorners() {
        float[] outline = WormholeButtonFx.chamferedOutline(0f, 0f, 100f, 40f, 7f);

        assertArrayEquals(new float[]{7f, 0f, 93f, 0f, 100f, 7f, 100f, 33f, 93f, 40f, 7f, 40f, 0f, 33f, 0f, 7f}, outline);
    }

    @Test
    void thePulseDepthSetsHowFarTheGlowAndMouthSwing() {
        WormholeButtonFx.Intensity steady = new WormholeButtonFx.Intensity(0.3f, 0f);
        WormholeButtonFx.Intensity deep = new WormholeButtonFx.Intensity(1f, 0.7f);

        assertEquals(1f, WormholeButtonFx.glowScale(steady, 0f), 1e-6f);
        assertEquals(1f, WormholeButtonFx.glowScale(steady, 1f), 1e-6f);
        assertEquals(1f, WormholeButtonFx.mouthScale(steady, 0f), 1e-6f);
        assertEquals(0.3f, WormholeButtonFx.glowScale(deep, 0f), 1e-6f);
        assertEquals(1f, WormholeButtonFx.glowScale(deep, 1f), 1e-6f);
        assertEquals(1f - WormholeButtonFx.MOUTH_PULSE_SHARE * 0.7f, WormholeButtonFx.mouthScale(deep, 0f), 1e-6f);
        assertEquals(1f, WormholeButtonFx.mouthScale(deep, 1f), 1e-6f);
    }
}
