package exiledsector.ui.util;

import com.fs.starfarer.api.graphics.SpriteAPI;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class HoloBeamsTest {

    @Test
    void ringArtIsHiddenWhileItsLineWouldBeSubPixel() {
        assertEquals(0f, HoloBeams.ringArtShare(HoloBeams.RING_LINE_FADE_FROM), 1e-6f);
        assertEquals(0f, HoloBeams.ringArtShare(0.2f), 1e-6f);
    }

    @Test
    void ringArtFullyReplacesTheBeamCircleOnceItsLineIsVisible() {
        assertEquals(1f, HoloBeams.ringArtShare(HoloBeams.RING_LINE_FADE_TO), 1e-6f);
        assertEquals(1f, HoloBeams.ringArtShare(5f), 1e-6f);
    }

    @Test
    void ringArtFadesInBetween() {
        float midway = (HoloBeams.RING_LINE_FADE_FROM + HoloBeams.RING_LINE_FADE_TO) / 2f;

        assertEquals(0.5f, HoloBeams.ringArtShare(midway), 1e-6f);
    }

    @Test
    void theCorePenWhitensTheColourWhileTheHaloKeepsIt() {
        SpriteAPI texture = mock(SpriteAPI.class);
        HoloBeams.Pen core = new HoloBeams.Pen(false);
        HoloBeams.Pen halo = new HoloBeams.Pen(true);
        Color orange = new Color(255, 120, 30, 200);

        core.load(orange, 2f, 0.7f, texture);
        halo.load(orange, 2f, 0.7f, texture);

        try (RecordingGl gl = new RecordingGl()) {
            core.apply();
            halo.apply();

            assertEquals(List.of("color 255 181 131 " + (int) (225 * 0.7f), "color 255 120 30 " + (int) (200 * (0.7f * 1f * HoloBeams.HALO_ALPHA))),
                    gl.calls);
        }
    }

    @Test
    void thinStrokesFadeInsteadOfThinning() {
        SpriteAPI texture = mock(SpriteAPI.class);
        HoloBeams.Pen core = new HoloBeams.Pen(false);

        core.load(Color.WHITE, 0.75f, 1f, texture);

        assertEquals(127, core.glAlpha());
    }
}
