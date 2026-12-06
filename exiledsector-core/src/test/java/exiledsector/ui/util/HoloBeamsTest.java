package exiledsector.ui.util;

import com.fs.starfarer.api.graphics.SpriteAPI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.awt.Color;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class HoloBeamsTest {

    static Stream<Arguments> ringLineWidths() {
        float midway = (HoloBeams.RING_LINE_FADE_FROM + HoloBeams.RING_LINE_FADE_TO) / 2f;
        return Stream.of(
                Arguments.of("hidden at the fade start", HoloBeams.RING_LINE_FADE_FROM, 0f),
                Arguments.of("hidden while sub-pixel", 0.2f, 0f),
                Arguments.of("half shown midway", midway, 0.5f),
                Arguments.of("full at the fade end", HoloBeams.RING_LINE_FADE_TO, 1f),
                Arguments.of("full once clearly visible", 5f, 1f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ringLineWidths")
    void ringArtFadesInAsItsLineBecomesVisible(String situation, float ringLineWidth, float expectedShare) {
        assertEquals(expectedShare, HoloBeams.ringArtShare(ringLineWidth), 1e-6f);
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

            String whitenedOrange = "color 255 " + HoloBeams.Pen.whitened(120) + " " + HoloBeams.Pen.whitened(30) + " "
                    + (int) (HoloBeams.Pen.whitened(200) * 0.7f);
            assertEquals(List.of(whitenedOrange, "color 255 120 30 " + (int) (200 * (0.7f * 1f * HoloBeams.HALO_ALPHA))),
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
