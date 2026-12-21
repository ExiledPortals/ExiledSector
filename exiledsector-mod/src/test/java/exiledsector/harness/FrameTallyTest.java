package exiledsector.harness;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FrameTallyTest {

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final long STEADY_FRAME_NANOS = 20 * NANOS_PER_MILLI;
    private static final long SLOW_FRAME_NANOS = 200 * NANOS_PER_MILLI;
    private static final int STEADY_FRAMES = 100;
    private static final int STEPS_PER_FRAME = 4;

    @Test
    void framesComeFromRenderedFramesAndStepsFromEngineStepsUntilTheTallyStops() throws Exception {
        FrameTally tally = FrameTally.start(0L);
        long frameNanos = 0L;
        for (int frame = 0; frame < STEADY_FRAMES; frame++) {
            frameNanos += STEADY_FRAME_NANOS;
            FrameTally.frameRendered(frameNanos);
            for (int step = 0; step < STEPS_PER_FRAME; step++) {
                tally.engineStepped(NANOS_PER_MILLI / 10);
            }
        }
        frameNanos += SLOW_FRAME_NANOS;
        FrameTally.frameRendered(frameNanos);
        tally.stop();
        FrameTally.frameRendered(frameNanos + SLOW_FRAME_NANOS);

        JSONObject frames = tally.toJson(40f, frameNanos);

        assertEquals(STEADY_FRAMES + 1, frames.getInt("frames"));
        assertEquals(STEADY_FRAMES * STEPS_PER_FRAME, frames.getInt("engineSteps"));
        assertEquals(2.2d, frames.getDouble("wallSeconds"), 1e-9);
        assertEquals(40d / 2.2d, frames.getDouble("combatSecondsPerWallSecond"), 1e-6);
        assertEquals(2200d / (STEADY_FRAMES + 1), frames.getDouble("meanFrameMillis"), 1e-6);
        assertEquals(20.5d, frames.getDouble("medianFrameMillis"), 1e-9);
        assertEquals(20.5d, frames.getDouble("p95FrameMillis"), 1e-9);
        assertEquals(200d, frames.getDouble("longestFrameMillis"), 1e-9);
        assertEquals(1, frames.getInt("framesOver50Millis"));
        assertEquals(0.4d * STEADY_FRAMES / (STEADY_FRAMES + 1), frames.getDouble("recordBattleMillisPerFrame"), 1e-9);
    }

    @Test
    void eachSampleMeasuresThePaceSinceTheSampleBefore() throws Exception {
        FrameTally tally = FrameTally.start(0L);
        for (int frame = 1; frame <= STEADY_FRAMES; frame++) {
            FrameTally.frameRendered(frame * STEADY_FRAME_NANOS);
        }
        JSONObject firstSample = tally.sample(30f, 2000 * NANOS_PER_MILLI);
        FrameTally.frameRendered(2000 * NANOS_PER_MILLI + SLOW_FRAME_NANOS);
        JSONObject secondSample = tally.sample(31f, 2000 * NANOS_PER_MILLI + SLOW_FRAME_NANOS);
        tally.stop();

        assertEquals(STEADY_FRAMES, firstSample.getInt("frames"));
        assertEquals(15d, firstSample.getDouble("combatSecondsPerWallSecond"), 1e-9);
        assertEquals(1, secondSample.getInt("frames"));
        assertEquals(200d, secondSample.getDouble("meanFrameMillis"), 1e-9);
        assertEquals(5d, secondSample.getDouble("combatSecondsPerWallSecond"), 1e-9);
    }
}
