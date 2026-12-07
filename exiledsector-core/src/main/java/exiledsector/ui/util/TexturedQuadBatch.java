package exiledsector.ui.util;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.Fade;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public final class TexturedQuadBatch implements AutoCloseable {

    private float textureLeft;
    private float textureBottom;
    private float textureRight;
    private float textureTop;
    private boolean drawing;

    public TexturedQuadBatch beginNormal(SpriteAPI texture) {
        return begin(texture, GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public TexturedQuadBatch beginAdditive(SpriteAPI texture) {
        return begin(texture, GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    }

    private TexturedQuadBatch begin(SpriteAPI texture, int sourceFactor, int destinationFactor) {
        if (drawing) {
            throw new IllegalStateException("TexturedQuadBatch begun twice without closing");
        }
        textureLeft = texture.getTexX();
        textureBottom = texture.getTexY();
        textureRight = textureLeft + texture.getTexWidth();
        textureTop = textureBottom + texture.getTexHeight();
        GlScope.textured(sourceFactor, destinationFactor);
        drawing = true;
        texture.bindTexture();
        GL11.glBegin(GL11.GL_QUADS);
        return this;
    }

    public void quadAtCenter(float centerX, float centerY, float quadWidth, float quadHeight, float angleDeg, Color tint,
                             float alphaMult) {
        quad(centerX, centerY, quadWidth, quadHeight, angleDeg, tint, alphaMult, textureLeft, textureBottom, textureRight, textureTop);
    }

    public void bandAtCenter(float bottomFraction, float topFraction, float centerX, float centerY, float quadWidth, float quadHeight,
                             float angleDeg, Color tint, float alphaMult) {
        float bottom = Fade.unit(bottomFraction);
        float top = Math.max(bottom, Math.min(1f, topFraction));
        if (top <= bottom) {
            return;
        }
        float localOffsetY = ((bottom + top) / 2f - 0.5f) * quadHeight;
        double angle = Math.toRadians(angleDeg);
        float bandCenterX = centerX - localOffsetY * (float) Math.sin(angle);
        float bandCenterY = centerY + localOffsetY * (float) Math.cos(angle);
        float textureHeight = textureTop - textureBottom;
        quad(bandCenterX, bandCenterY, quadWidth, (top - bottom) * quadHeight, angleDeg, tint, alphaMult,
                textureLeft, textureBottom + textureHeight * bottom, textureRight, textureBottom + textureHeight * top);
    }

    public void cellAtCenter(int columns, int rows, int cell, float centerX, float centerY, float quadWidth, float quadHeight, float angleDeg,
                             Color tint, float alphaMult) {
        int safeColumns = Math.max(1, columns);
        int safeRows = Math.max(1, rows);
        int wrapped = Math.floorMod(cell, safeColumns * safeRows);
        float cellWidth = (textureRight - textureLeft) / safeColumns;
        float cellHeight = (textureTop - textureBottom) / safeRows;
        float cellLeft = textureLeft + wrapped % safeColumns * cellWidth;
        float cellBottom = textureBottom + wrapped / safeColumns * cellHeight;
        quad(centerX, centerY, quadWidth, quadHeight, angleDeg, tint, alphaMult, cellLeft, cellBottom, cellLeft + cellWidth, cellBottom + cellHeight);
    }

    public void color(Color tint, float alphaMult) {
        GL11.glColor4ub((byte) tint.getRed(), (byte) tint.getGreen(), (byte) tint.getBlue(), (byte) (int) (tint.getAlpha() * alphaMult));
    }

    public void meshVertex(float spriteFractionX, float spriteFractionY, float x, float y) {
        GL11.glTexCoord2f(Fade.lerp(textureLeft, textureRight, spriteFractionX), Fade.lerp(textureBottom, textureTop, spriteFractionY));
        GL11.glVertex2f(x, y);
    }

    private void quad(float centerX, float centerY, float quadWidth, float quadHeight, float angleDeg, Color tint, float alphaMult,
                      float left, float bottom, float right, float top) {
        color(tint, alphaMult);
        float halfWidth = quadWidth / 2f;
        float halfHeight = quadHeight / 2f;
        float cos = 1f;
        float sin = 0f;
        if (angleDeg != 0f) {
            double angle = Math.toRadians(angleDeg);
            cos = (float) Math.cos(angle);
            sin = (float) Math.sin(angle);
        }
        corner(centerX, centerY, -halfWidth, -halfHeight, cos, sin, left, bottom);
        corner(centerX, centerY, -halfWidth, halfHeight, cos, sin, left, top);
        corner(centerX, centerY, halfWidth, halfHeight, cos, sin, right, top);
        corner(centerX, centerY, halfWidth, -halfHeight, cos, sin, right, bottom);
    }

    private static void corner(float centerX, float centerY, float offsetX, float offsetY, float cos, float sin, float textureX,
                               float textureY) {
        GL11.glTexCoord2f(textureX, textureY);
        GL11.glVertex2f(centerX + offsetX * cos - offsetY * sin, centerY + offsetX * sin + offsetY * cos);
    }

    @Override
    public void close() {
        if (!drawing) {
            return;
        }
        drawing = false;
        try {
            GL11.glEnd();
        } finally {
            GlScope.restore();
        }
    }
}
