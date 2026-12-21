package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class FrameTally {

    static final float SAMPLE_COMBAT_SECONDS = 30f;
    static final float BUCKET_MILLIS = 0.5f;
    static final int BUCKET_COUNT = 4000;
    private static final double NANOS_PER_MILLI = 1_000_000d;
    private static final double MILLIS_PER_SECOND = 1000d;
    private static final double SLOW_FRAME_MILLIS = 50d;

    private static FrameTally recording;

    private final int[] frameCountsByBucket = new int[BUCKET_COUNT];
    private final JSONArray samples = new JSONArray();
    private final long startNanos;
    private long lastFrameNanos;
    private int frames;
    private int slowFrames;
    private double frameMillisTotal;
    private double longestFrameMillis;
    private int engineSteps;
    private long harnessNanos;
    private float lastSampleCombatSeconds;
    private long lastSampleNanos;
    private int lastSampleFrames;
    private int lastSampleEngineSteps;

    private FrameTally(long startNanos) {
        this.startNanos = startNanos;
        this.lastFrameNanos = startNanos;
        this.lastSampleNanos = startNanos;
    }

    static FrameTally start(long startNanos) {
        recording = new FrameTally(startNanos);
        return recording;
    }

    static void frameRendered(long frameNanos) {
        if (recording != null) {
            recording.addFrame(frameNanos);
        }
    }

    void stop() {
        if (recording == this) {
            recording = null;
        }
    }

    void addFrame(long frameNanos) {
        double frameMillis = (frameNanos - lastFrameNanos) / NANOS_PER_MILLI;
        lastFrameNanos = frameNanos;
        frames++;
        frameMillisTotal += frameMillis;
        longestFrameMillis = Math.max(longestFrameMillis, frameMillis);
        if (frameMillis >= SLOW_FRAME_MILLIS) {
            slowFrames++;
        }
        frameCountsByBucket[Math.min(BUCKET_COUNT - 1, (int) (frameMillis / BUCKET_MILLIS))]++;
    }

    void engineStepped(long harnessWorkNanos) {
        engineSteps++;
        harnessNanos += harnessWorkNanos;
    }

    void sampleIfDue(CombatEngineAPI engine, float combatSeconds, long nowNanos) throws JSONException {
        if (combatSeconds - lastSampleCombatSeconds < SAMPLE_COMBAT_SECONDS) {
            return;
        }
        samples.put(sample(combatSeconds, nowNanos).put("ships", engine.getShips().size()).put("projectiles", engine.getProjectiles().size())
                .put("missiles", engine.getMissiles().size()).put("asteroids", engine.getAsteroids().size()));
    }

    JSONObject sample(float combatSeconds, long nowNanos) throws JSONException {
        int sampleFrames = frames - lastSampleFrames;
        double sampleWallSeconds = (nowNanos - lastSampleNanos) / NANOS_PER_MILLI / MILLIS_PER_SECOND;
        JSONObject sampleJson = new JSONObject().put("combatSeconds", combatSeconds).put("wallSeconds", (nowNanos - startNanos) / NANOS_PER_MILLI / MILLIS_PER_SECOND)
                .put("frames", sampleFrames).put("engineSteps", engineSteps - lastSampleEngineSteps)
                .put("meanFrameMillis", sampleFrames == 0 ? 0d : sampleWallSeconds * MILLIS_PER_SECOND / sampleFrames)
                .put("combatSecondsPerWallSecond", sampleWallSeconds <= 0d ? 0d : (combatSeconds - lastSampleCombatSeconds) / sampleWallSeconds);
        lastSampleCombatSeconds = combatSeconds;
        lastSampleNanos = nowNanos;
        lastSampleFrames = frames;
        lastSampleEngineSteps = engineSteps;
        return sampleJson;
    }

    double percentileFrameMillis(double fraction) {
        if (frames == 0) {
            return 0d;
        }
        int wanted = (int) Math.ceil(frames * fraction);
        int seen = 0;
        for (int bucket = 0; bucket < BUCKET_COUNT; bucket++) {
            seen += frameCountsByBucket[bucket];
            if (seen >= wanted) {
                return (bucket + 1) * (double) BUCKET_MILLIS;
            }
        }
        return BUCKET_COUNT * (double) BUCKET_MILLIS;
    }

    JSONObject toJson(float combatSeconds, long nowNanos) throws JSONException {
        double wallSeconds = (nowNanos - startNanos) / NANOS_PER_MILLI / MILLIS_PER_SECOND;
        return new JSONObject().put("wallSeconds", wallSeconds).put("frames", frames).put("engineSteps", engineSteps)
                .put("engineStepsPerFrame", frames == 0 ? 0d : (double) engineSteps / frames)
                .put("framesPerCombatSecond", combatSeconds > 0f ? frames / combatSeconds : 0d)
                .put("combatSecondsPerWallSecond", wallSeconds > 0d ? combatSeconds / wallSeconds : 0d)
                .put("meanFrameMillis", frames == 0 ? 0d : frameMillisTotal / frames).put("medianFrameMillis", percentileFrameMillis(0.5d))
                .put("p95FrameMillis", percentileFrameMillis(0.95d)).put("p99FrameMillis", percentileFrameMillis(0.99d))
                .put("longestFrameMillis", longestFrameMillis).put("framesOver50Millis", slowFrames)
                .put("recordBattleMillisPerFrame", frames == 0 ? 0d : harnessNanos / NANOS_PER_MILLI / frames).put("samples", samples);
    }
}
