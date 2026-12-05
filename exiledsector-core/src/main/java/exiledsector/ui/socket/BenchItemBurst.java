package exiledsector.ui.socket;

import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.HoloBeams;
import exiledsector.ui.util.HoloShapes;
import exiledsector.ui.util.SpriteDraw;

import java.awt.Color;
import java.util.SplittableRandom;

final class BenchItemBurst {

    static final float SECONDS = 1.2f;
    static final float ARC_SHARE = 0.7f;
    static final float ARC_FLICKER_SECONDS = 0.06f;
    static final int ARC_COUNT = 7;
    static final int ARC_SEGMENTS = 6;
    static final float ARC_JITTER_SHARE = 0.18f;
    static final String GLOW_TEXTURE = "graphics/fx/hit_glow.png";
    static final String RING_TEXTURE = "graphics/fx/explosion_ring0.png";
    static final Color EMP_RED = new Color(255, 55, 45);
    static final Color HOT_CORE = new Color(255, 205, 195);
    private static final SpriteCache SPRITES = new SpriteCache(BenchItemBurst.class);

    private float elapsedSeconds = -1f;
    private long seed;

    void start(long burstSeed) {
        elapsedSeconds = 0f;
        seed = burstSeed;
    }

    boolean started() {
        return elapsedSeconds >= 0f;
    }

    boolean finished() {
        return elapsedSeconds >= SECONDS;
    }

    void advance(float amount) {
        if (started()) {
            elapsedSeconds = Math.min(SECONDS, elapsedSeconds + amount);
        }
    }

    void render(float cx, float cy, float radius, float alpha) {
        if (!started() || finished() || alpha <= 0f) {
            return;
        }
        float progress = elapsedSeconds / SECONDS;
        float spread = Fade.easeOut(progress);
        float fade = 1f - progress;
        float ringSize = radius * 2f * (0.3f + 2.2f * spread);
        SpriteDraw.drawAdditiveAtCenter(SPRITES, RING_TEXTURE, cx, cy, ringSize, ringSize, EMP_RED, fade * alpha, progress * 60f);
        float glowSize = radius * 2f * (0.6f + 1.4f * spread);
        SpriteDraw.drawAdditiveAtCenter(SPRITES, GLOW_TEXTURE, cx, cy, glowSize, glowSize, EMP_RED, fade * fade * alpha);
        float coreFade = Math.max(0f, 1f - progress * 3f);
        if (coreFade > 0f) {
            float coreSize = radius * (0.8f + 0.6f * spread);
            SpriteDraw.drawAdditiveAtCenter(SPRITES, GLOW_TEXTURE, cx, cy, coreSize, coreSize, HOT_CORE, coreFade * alpha);
        }
        if (progress < ARC_SHARE) {
            try (GlScope arcs = GlScope.flat().additive()) {
                renderArcs(cx, cy, radius, (1f - progress / ARC_SHARE) * alpha);
            }
        }
    }

    private void renderArcs(float cx, float cy, float radius, float alpha) {
        long flicker = (long) (elapsedSeconds / ARC_FLICKER_SECONDS);
        for (int arc = 0; arc < ARC_COUNT; arc++) {
            SplittableRandom random = new SplittableRandom(seed ^ (flicker * 31L + arc) * 0x9E3779B97F4A7C15L);
            float angle = HoloShapes.TWO_PI * (arc + random.nextFloat() * 0.6f) / ARC_COUNT;
            float reach = radius * (0.6f + 0.7f * random.nextFloat());
            float jitter = reach * ARC_JITTER_SHARE;
            float fromX = cx;
            float fromY = cy;
            for (int segment = 1; segment <= ARC_SEGMENTS; segment++) {
                float along = reach * segment / ARC_SEGMENTS;
                float sideways = segment == ARC_SEGMENTS ? 0f : (random.nextFloat() * 2f - 1f) * jitter;
                float toX = cx + (float) Math.cos(angle) * along - (float) Math.sin(angle) * sideways;
                float toY = cy + (float) Math.sin(angle) * along + (float) Math.cos(angle) * sideways;
                HoloBeams.line(fromX, fromY, toX, toY, 3f, EMP_RED, alpha);
                HoloBeams.line(fromX, fromY, toX, toY, 1f, HOT_CORE, alpha);
                fromX = toX;
                fromY = toY;
            }
        }
    }
}
