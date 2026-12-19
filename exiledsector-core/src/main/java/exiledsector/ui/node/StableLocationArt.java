package exiledsector.ui.node;

import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.SpriteDraw;

import java.awt.Color;

public final class StableLocationArt {

    private static final Color STABLE_LOCATION_COLOR = new Color(150, 205, 255);
    private static final float PULSE_PERIOD_SECONDS = 4f;

    private static final String GLOW_TEXTURE_PATH = "graphics/fx/hit_glow.png";
    private static final float GLOW_SIZE_RATIO = 1.5f;
    private static final float GLOW_MIN_ALPHA = 0.12f;
    private static final float GLOW_MAX_ALPHA = 0.32f;
    private static final float PULSE_END_RADIUS_FRACTION = 1.9f;
    private static final float PULSE_ALPHA = 0.55f;
    private static final int PHASE_STEPS = 256;

    private final NodeRingArt ringArt;
    private final NodeBeams beams;
    private final SpriteCache spriteCache = new SpriteCache(StableLocationArt.class);

    public StableLocationArt(NodeRingArt ringArt, NodeBeams beams) {
        this.ringArt = ringArt;
        this.beams = beams;
    }

    public static float reach(float footprintSize) {
        return Math.max(footprintSize * GLOW_SIZE_RATIO, footprintSize * PULSE_END_RADIUS_FRACTION) / 2f;
    }

    public void drawGlow(float cx, float cy, float footprintSize, String nodeId, float alphaMult) {
        float size = footprintSize * GLOW_SIZE_RATIO;
        float glowAlpha = Fade.lerp(GLOW_MAX_ALPHA, GLOW_MIN_ALPHA, pulseProgress(nodeId));
        SpriteDraw.drawAdditiveAtCenter(spriteCache, GLOW_TEXTURE_PATH, cx, cy, size, size, STABLE_LOCATION_COLOR, glowAlpha * alphaMult);
    }

    public void drawPulse(float cx, float cy, float ringRadius, String nodeId, float alphaMult, float widthScale) {
        float progress = pulseProgress(nodeId);
        float pulseRadius = ringRadius * Fade.lerp(1f, PULSE_END_RADIUS_FRACTION, Fade.easeOut(progress));
        beams.ring(cx, cy, pulseRadius, null, beams.lit(STABLE_LOCATION_COLOR), (1f - progress) * PULSE_ALPHA * alphaMult, widthScale);
    }

    private float pulseProgress(String nodeId) {
        float phaseOffset = Math.floorMod(nodeId.hashCode(), PHASE_STEPS) / (float) PHASE_STEPS;
        return Fade.cycle(ringArt.elapsedSeconds() + phaseOffset * PULSE_PERIOD_SECONDS, PULSE_PERIOD_SECONDS);
    }
}
