package exiledsector.ui.atlas;

import exiledsector.charts.tree.AtlasBodyArt.Field;
import exiledsector.charts.tree.AtlasBodyArt.Flare;
import exiledsector.charts.tree.AtlasBodyArt.Nebula;
import exiledsector.ui.atlas.AtlasBodyPainter.Lighting;
import exiledsector.ui.decoration.ConvoyOrbit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlareWeatherTest {

    private static final int SEED = 211;
    private static final float FRAME_SECONDS = 0.02f;
    private static final float WATCH_SECONDS = 1200f;

    @Test
    void solarMaximumFlaresMostOftenAndPerfectLightLeastOften() {
        int often = flaresSeen(FlareWeather.OFTEN, Lighting.LIT);
        int plain = flaresSeen(FlareWeather.PLAIN, Lighting.LIT);
        int gentle = flaresSeen(FlareWeather.GENTLE, Lighting.LIT);
        int perfect = flaresSeen(FlareWeather.PERFECT, Lighting.LIT);

        assertTrue(often > plain * 3, often + " often against " + plain + " plain");
        assertTrue(plain > gentle, plain + " plain against " + gentle + " gentle");
        assertTrue(gentle > perfect, gentle + " gentle against " + perfect + " perfect");
        assertTrue(perfect > 0);
        assertTrue(FlareWeather.GENTLE.rise().lift() < FlareWeather.PLAIN.rise().lift());
        assertTrue(FlareWeather.GENTLE.burstShare() * FlareWeather.GENTLE.slotSeconds()
                > FlareWeather.OFTEN.burstShare() * FlareWeather.OFTEN.slotSeconds());
    }

    static Stream<Arguments> weatherStyles() {
        return Stream.of(
                Arguments.of("no flare", FlareWeather.styleOf(Flare.NONE), FlareWeather.PLAIN),
                Arguments.of("a plain flare", FlareWeather.styleOf(Flare.PLAIN), FlareWeather.PLAIN),
                Arguments.of("an often flare", FlareWeather.styleOf(Flare.OFTEN), FlareWeather.OFTEN),
                Arguments.of("a warm flare", FlareWeather.styleOf(Flare.WARM), FlareWeather.WARM),
                Arguments.of("a gentle flare", FlareWeather.styleOf(Flare.GENTLE), FlareWeather.GENTLE),
                Arguments.of("a perfect flare", FlareWeather.styleOf(Flare.PERFECT), FlareWeather.PERFECT),
                Arguments.of("a licking flare", FlareWeather.styleOf(Flare.LICKING), FlareWeather.LICKING),
                Arguments.of("a surge flare", FlareWeather.styleOf(Flare.SURGE), FlareWeather.SURGE),
                Arguments.of("no field", MagneticWeather.styleOf(Field.NONE), MagneticWeather.PLAIN),
                Arguments.of("a plain field", MagneticWeather.styleOf(Field.PLAIN), MagneticWeather.PLAIN),
                Arguments.of("a charged field", MagneticWeather.styleOf(Field.CHARGED), MagneticWeather.CHARGED),
                Arguments.of("a harvest field", MagneticWeather.styleOf(Field.HARVEST), MagneticWeather.HARVEST),
                Arguments.of("an ion field", MagneticWeather.styleOf(Field.ION), MagneticWeather.ION),
                Arguments.of("a surge field", MagneticWeather.styleOf(Field.SURGE), MagneticWeather.SURGE),
                Arguments.of("no nebula style", NebulaWeather.styleOf(Nebula.NONE), NebulaWeather.PUFF),
                Arguments.of("a puff nebula", NebulaWeather.styleOf(Nebula.PUFF), NebulaWeather.PUFF),
                Arguments.of("a trails nebula", NebulaWeather.styleOf(Nebula.TRAILS), NebulaWeather.TRAILS),
                Arguments.of("a settling nebula", NebulaWeather.styleOf(Nebula.SETTLING), NebulaWeather.SETTLING),
                Arguments.of("an ionized nebula", NebulaWeather.styleOf(Nebula.IONIZED), NebulaWeather.IONIZED));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("weatherStyles")
    void everyWeatherHasItsOwnLookAndNoneFallsBackToThePlainOne(String label, Object style, Object expected) {
        assertSame(expected, style);
    }

    @Test
    void aMirrorDoesNotGlintWithoutAFlare() {
        assertEquals(0f, FlareWeather.glint(-1f));
    }

    @Test
    void anUntakenStarFlaresLessOftenAndMoreFaintlyThanATakenOne() {
        int lit = flaresSeen(FlareWeather.PLAIN, Lighting.LIT);
        int available = flaresSeen(FlareWeather.PLAIN, Lighting.AVAILABLE);
        int dull = flaresSeen(FlareWeather.PLAIN, Lighting.DULL);

        assertTrue(lit > available && available > dull, lit + " / " + available + " / " + dull);
        assertTrue(dull > 0);
        assertEquals(1f, FlareWeather.glowShare(Lighting.LIT));
        assertTrue(FlareWeather.glowShare(Lighting.LIT) > FlareWeather.glowShare(Lighting.AVAILABLE));
        assertTrue(FlareWeather.glowShare(Lighting.AVAILABLE) > FlareWeather.glowShare(Lighting.DULL));
        assertTrue(FlareWeather.glowShare(Lighting.DULL) > 0f);
    }

    @Test
    void aFlareInProgressCarriesOnSmoothlyWhenTheNodeIsTaken() {
        float flareSeconds = firstFlareStart(FlareWeather.WARM, 0) + 0.3f;
        float before = FlareWeather.progress(FlareWeather.streamSeed(SEED, 0), flareSeconds, FlareWeather.WARM);
        float step = FRAME_SECONDS * StormWeather.pace(Lighting.LIT);
        float after = FlareWeather.progress(FlareWeather.streamSeed(SEED, 0), flareSeconds + step, FlareWeather.WARM);
        float burstSeconds = FlareWeather.WARM.slotSeconds() * FlareWeather.WARM.burstShare();

        assertTrue(before >= 0f && after > before, before + " then " + after);
        assertEquals(step / burstSeconds, after - before, 0.001f);
    }

    @Test
    void theSameMomentAlwaysDrawsTheSameFlareAndEachStreamKeepsItsOwnBeat() {
        int shared = 0;
        int sampled = 0;
        for (float seconds = 0f; seconds < 300f; seconds += 0.37f) {
            int first = FlareWeather.streamSeed(SEED, 0);
            int second = FlareWeather.streamSeed(SEED, 1);
            assertEquals(FlareWeather.progress(first, seconds, FlareWeather.OFTEN), FlareWeather.progress(first, seconds, FlareWeather.OFTEN));
            boolean firstFlaring = FlareWeather.progress(first, seconds, FlareWeather.OFTEN) >= 0f;
            boolean secondFlaring = FlareWeather.progress(second, seconds, FlareWeather.OFTEN) >= 0f;
            if (firstFlaring == secondFlaring) {
                shared++;
            }
            sampled++;
        }

        assertTrue(shared < sampled * 0.9f, shared + " of " + sampled);
    }

    @Test
    void perfectFlaresStepRoundTheStarByTheGoldenAngle() {
        int streamSeed = FlareWeather.streamSeed(SEED, 0);
        for (int slot = 0; slot < 20; slot++) {
            float angle = FlareWeather.angleDegrees(Flare.PERFECT, streamSeed, slot, 0f, 0f);
            float next = FlareWeather.angleDegrees(Flare.PERFECT, streamSeed, slot + 1, 0f, 0f);
            assertEquals(FlareWeather.GOLDEN_ANGLE_DEGREES, next - angle, 0.01f);
        }
    }

    @Test
    void lickingFlaresReachOutTowardTheOrbitingConvoyAndPastIt() {
        float headingDegrees = -40f;
        int streamSeed = FlareWeather.streamSeed(SEED, 1);
        for (int slot = -20; slot < 200; slot++) {
            float flareSeconds = slot * 1.3f;
            float convoyDegrees = ConvoyOrbit.angleDegreesAt(headingDegrees, flareSeconds);
            float angle = FlareWeather.angleDegrees(Flare.LICKING, streamSeed, slot, headingDegrees, flareSeconds);
            assertTrue(Math.abs(angle - convoyDegrees) <= FlareWeather.LICK_SPREAD_DEGREES, "slot " + slot + " at " + angle);
        }

        assertTrue(1f + FlareWeather.LICKING.rise().lift() > ConvoyOrbit.ORBIT_SHARE);
    }

    @Test
    void otherFlaresLeaveFromAllRoundTheStar() {
        Set<Integer> quarters = new HashSet<>();
        int streamSeed = FlareWeather.streamSeed(SEED, 0);
        for (int slot = 0; slot < 40; slot++) {
            float angle = FlareWeather.angleDegrees(Flare.PLAIN, streamSeed, slot, 0f, 0f);
            assertTrue(angle >= 0f && angle < 360f);
            quarters.add((int) (angle / 90f));
        }

        assertEquals(4, quarters.size());
    }

    @Test
    void thePlainStyleTakesTheAnomalyColourAndTheOthersKeepTheirOwn() {
        Color anomaly = new Color(255, 228, 160);

        assertSame(anomaly, FlareWeather.PLAIN.colourOr(anomaly));
        assertSame(FlareWeather.WARM.colour(), FlareWeather.WARM.colourOr(anomaly));
    }

    @Test
    void theCoronaShimmerStaysBetweenNothingAndFull() {
        for (float seconds = 0f; seconds < 200f; seconds += 0.11f) {
            float shimmer = FlareWeather.shimmer(SEED, seconds);
            assertTrue(shimmer >= 0f && shimmer <= 1f, "at " + seconds + ": " + shimmer);
        }
    }

    private static int flaresSeen(FlareWeather.Style style, Lighting lighting) {
        int flares = 0;
        float flareSeconds = 0f;
        boolean[] flaring = new boolean[style.streams()];
        for (float realSeconds = 0f; realSeconds < WATCH_SECONDS; realSeconds += FRAME_SECONDS) {
            flareSeconds += FRAME_SECONDS * StormWeather.pace(lighting);
            for (int stream = 0; stream < style.streams(); stream++) {
                boolean now = FlareWeather.progress(FlareWeather.streamSeed(SEED, stream), flareSeconds, style) >= 0f;
                if (now && !flaring[stream]) {
                    flares++;
                }
                flaring[stream] = now;
            }
        }
        return flares;
    }

    private static float firstFlareStart(FlareWeather.Style style, int stream) {
        int streamSeed = FlareWeather.streamSeed(SEED, stream);
        boolean wasFlaring = true;
        for (float seconds = 0f; seconds < WATCH_SECONDS; seconds += FRAME_SECONDS) {
            boolean flaring = FlareWeather.progress(streamSeed, seconds, style) >= 0f;
            if (flaring && !wasFlaring) {
                return seconds;
            }
            wasFlaring = flaring;
        }
        throw new AssertionError("no flare");
    }
}
