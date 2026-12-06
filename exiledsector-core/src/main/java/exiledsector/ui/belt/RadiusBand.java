package exiledsector.ui.belt;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.CategorySprite;
import exiledsector.ui.util.GLDraw;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UnitCircle;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public final class RadiusBand {

    private static final float BAND_WIDTH_IN_TEXTURE = 256f;
    private static final int BAND_SEGMENTS = 256;
    private static final UnitCircle BAND_CIRCLE = UnitCircle.of(BAND_SEGMENTS);
    private static final float BAND_PULSE_SHARE = 0.25f;
    private static final float BAND_EDGE_TEXTURE_TRIM = 0.2f;
    private static final float BAND_SHIMMER_SHARE = 0.33f;
    private static final float PHASE_DEGREES_PER_SECOND = 60f;
    private static final int FIRST_BAND_WAVES = 29;
    private static final int SECOND_BAND_WAVES = 17;

    private final CategorySprite bandTexture = new CategorySprite("abilities", "neutrino_detector");
    private float phaseDegrees;

    public void advance(float amount) {
        phaseDegrees = (phaseDegrees + PHASE_DEGREES_PER_SECOND * amount) % 360f;
    }

    public void draw(float centreX, float centreY, float scale, float outerRadius, float thickness, Color color, float alpha) {
        SpriteAPI bandSprite = bandTexture.get();
        if (bandSprite == null || outerRadius <= 0f || thickness <= 0f || alpha <= 0f) {
            return;
        }
        try (GlScope scope = GlScope.textured(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)) {
            GL11.glPushMatrix();
            GL11.glTranslatef(centreX, centreY, 0f);
            GL11.glScalef(scale, scale, 1f);
            bandSprite.bindTexture();
            GLDraw.color(color, alpha);
            drawBand(bandSprite, outerRadius, thickness, 1, FIRST_BAND_WAVES, phaseDegrees, 0f);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            drawBand(bandSprite, outerRadius, thickness, 0, SECOND_BAND_WAVES, -phaseDegrees, 0.5f);
            GL11.glPopMatrix();
        }
    }

    private static void drawBand(SpriteAPI texture, float outerRadius, float thickness, int bandIndex, int waves, float phaseDegrees,
                                 float textureStartShare) {
        float anglePerSegment = (float) (Math.PI * 2 / BAND_SEGMENTS);
        float worldPerSegment = (outerRadius - thickness / 2f) * anglePerSegment;
        float shownBandWidth = BAND_WIDTH_IN_TEXTURE * (1f - BAND_EDGE_TEXTURE_TRIM);
        float rawTexPerSegment = worldPerSegment * texture.getTextureHeight() / texture.getHeight() * shownBandWidth / thickness;
        float texPerSegment = Math.max(1f, Math.round(rawTexPerSegment * BAND_SEGMENTS)) / BAND_SEGMENTS;
        float bandTexWidth = texture.getTextureWidth() * BAND_WIDTH_IN_TEXTURE / texture.getWidth();
        float edgeTX = (bandIndex + BAND_EDGE_TEXTURE_TRIM) * bandTexWidth;
        float innerTX = (bandIndex + 1) * bandTexWidth - 0.001f;
        RingWave wave = new RingWave(waves, (float) Math.toRadians(phaseDegrees), 1f);
        float pulseAmplitude = thickness * BAND_PULSE_SHARE;
        float shimmer = worldPerSegment * BAND_SHIMMER_SHARE;
        float texProgress = textureStartShare * BAND_SEGMENTS * texPerSegment;
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        for (int i = 0; i <= BAND_SEGMENTS; i++) {
            int segment = i % BAND_SEGMENTS;
            float cos = BAND_CIRCLE.cos(segment);
            float sin = BAND_CIRCLE.sin(segment);
            float waveCos = wave.cosAt(BAND_CIRCLE, segment);
            float waveSin = wave.sinAt(BAND_CIRCLE, segment);
            float innerRadius = outerRadius - thickness + waveSin * pulseAmplitude;
            GL11.glTexCoord2f(edgeTX, texProgress);
            GL11.glVertex2f(cos * outerRadius, sin * outerRadius);
            GL11.glTexCoord2f(innerTX, texProgress);
            GL11.glVertex2f(cos * innerRadius + waveCos * shimmer, sin * innerRadius + waveSin * shimmer);
            texProgress += texPerSegment;
        }
        GL11.glEnd();
    }
}
