package exiledsector.ui.atlas;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.DoubleUnaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarFlareGlowTest {

    @Test
    void aPerfectArchRisesSteadilyToItsFullHeight() {
        float previous = StarFlareGlow.archHeight(0f);
        assertEquals(0f, previous);
        for (float progress = 0.05f; progress <= 1f; progress += 0.05f) {
            float height = StarFlareGlow.archHeight(progress);
            assertTrue(height > previous, "at " + progress);
            previous = height;
        }

        assertEquals(StarFlareGlow.ARCH_HEIGHT, StarFlareGlow.archHeight(1f), 0.0001f);
    }

    static Stream<Arguments> arches() {
        return Stream.of(
                Arguments.of("a perfect flare's brightness", (DoubleUnaryOperator) progress -> StarFlareGlow.archAlpha((float) progress), true),
                Arguments.of("a perfect flare's profile", (DoubleUnaryOperator) along -> StarFlareGlow.archProfile((float) along), true),
                Arguments.of("a mirror's glint", (DoubleUnaryOperator) progress -> FlareWeather.glint((float) progress), true),
                Arguments.of("a spotlight ring's brightness", (DoubleUnaryOperator) progress -> AtlasSpotlight.ringAlpha((float) progress), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("arches")
    void archesStartAndEndDarkAndPeakHalfway(String label, DoubleUnaryOperator arch, boolean sineShaped) {
        assertEquals(0.0, arch.applyAsDouble(0.0), 0.0001);
        assertEquals(0.0, arch.applyAsDouble(1.0), 0.0001);
        assertEquals(1.0, arch.applyAsDouble(0.5), 0.0001);
        if (sineShaped) {
            assertTrue(arch.applyAsDouble(0.25) < arch.applyAsDouble(0.5));
            for (int step = 0; step <= 20; step++) {
                double along = step / 20.0;
                assertEquals(arch.applyAsDouble(along), arch.applyAsDouble(1.0 - along), 0.0001, "at " + along);
            }
        }
    }
}
