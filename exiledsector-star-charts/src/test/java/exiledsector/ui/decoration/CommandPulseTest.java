package exiledsector.ui.decoration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandPulseTest {

    private static final float DELTA = 0.001f;

    static Stream<Arguments> sweepsThenWaits() {
        AtlasShipGroup.SensorPing ping = new AtlasShipGroup.SensorPing(6f, 0f);
        AtlasShipGroup.SensorPing phasedPing = new AtlasShipGroup.SensorPing(6f, 2f);
        CommandPulse pulse = new CommandPulse(8f, 2f, 0f, 1, 100f, 0.6f);
        CommandPulse phasedPulse = new CommandPulse(8f, 2f, 3f, 1, 100f, 0.6f);
        DoubleUnaryOperator pingProgress = seconds -> ping.progressAt((float) seconds);
        DoubleUnaryOperator phasedPingProgress = seconds -> phasedPing.progressAt((float) seconds);
        DoubleUnaryOperator pulseProgress = seconds -> pulse.ringProgressAt(0, (float) seconds);
        DoubleUnaryOperator phasedPulseProgress = seconds -> phasedPulse.ringProgressAt(0, (float) seconds);
        return Stream.of(
                Arguments.of("a ping starts its sweep", pingProgress, 0f, 0f),
                Arguments.of("a ping is halfway out", pingProgress, AtlasShipGroup.PING_SECONDS / 2f, 0.5f),
                Arguments.of("a ping waits after its sweep", pingProgress, AtlasShipGroup.PING_SECONDS + 0.1f, -1f),
                Arguments.of("a ping sweeps again next interval", pingProgress, 6f + AtlasShipGroup.PING_SECONDS / 2f, 0.5f),
                Arguments.of("a phased ping fires at its phase", phasedPingProgress, 4f, 0f),
                Arguments.of("a phased ping waits at the start", phasedPingProgress, 0f, -1f),
                Arguments.of("a pulse starts its sweep", pulseProgress, 0f, 0f),
                Arguments.of("a pulse is halfway out", pulseProgress, 1f, 0.5f),
                Arguments.of("a pulse waits after its sweep", pulseProgress, 2.5f, -1f),
                Arguments.of("a pulse sweeps again next interval", pulseProgress, 8.5f, 0.25f),
                Arguments.of("a phased pulse fires at its phase", phasedPulseProgress, 5f, 0f),
                Arguments.of("a phased pulse waits at the start", phasedPulseProgress, 0f, -1f),
                Arguments.of("a phased pulse fires before the clock starts", phasedPulseProgress, -2f, 0.5f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sweepsThenWaits")
    void pingsAndPulsesSweepOutThenWaitForTheirNextBeat(String label, DoubleUnaryOperator progress, float seconds, float expected) {
        assertEquals(expected, progress.applyAsDouble(seconds), DELTA);
    }

    @Test
    void aLaterRingFollowsTheFirstByTheRingGap() {
        CommandPulse pulse = new CommandPulse(10f, 4f, 0f, 2, 100f, 0.85f);

        assertEquals(-1f, pulse.ringProgressAt(1, 0.5f), DELTA);
        assertEquals(pulse.ringProgressAt(0, 1f), pulse.ringProgressAt(1, 1f + CommandPulse.RING_GAP_SECONDS), DELTA);
    }

    @Test
    void aHeavyPulseIsSlowerRarerStrongerAndDoubleRinged() {
        for (int seed = 0; seed < 20; seed++) {
            CommandPulse steady = CommandPulse.steady(100f, new Random(seed));
            CommandPulse heavy = CommandPulse.heavy(100f, new Random(seed));

            assertTrue(heavy.sweepSeconds() > steady.sweepSeconds());
            assertTrue(heavy.intervalSeconds() > steady.intervalSeconds());
            assertTrue(heavy.strength() > steady.strength());
            assertEquals(1, steady.rings());
            assertEquals(CommandPulse.HEAVY_RINGS, heavy.rings());
            assertTrue(steady.phaseSeconds() >= 0f && steady.phaseSeconds() < steady.intervalSeconds());
            assertTrue(steady.sweepSeconds() < steady.intervalSeconds());
        }
    }

    @Test
    void twoFacingPulsesClashBrightestWhenTheirRingsMeetHalfwayAndNotAtAllWhileIdle() {
        CommandPulse pulse = new CommandPulse(8f, 2f, 0f, 1, 100f, 0.6f);
        float distance = 50f;

        assertEquals(0.5f, pulse.meetingProgress(distance), DELTA);
        assertEquals(1f, pulse.clashAt(1f, distance), DELTA);
        assertTrue(pulse.clashAt(0.2f, distance) == 0f);
        assertTrue(pulse.clashAt(1.2f, distance) > 0f && pulse.clashAt(1.2f, distance) < 1f);
        assertEquals(0f, pulse.clashAt(5f, distance), DELTA);
        assertEquals(0f, pulse.clashAt(1f, 150f), DELTA);
    }
}
