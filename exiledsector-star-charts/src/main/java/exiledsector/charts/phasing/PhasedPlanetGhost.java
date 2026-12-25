package exiledsector.charts.phasing;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.GlScope;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

final class PhasedPlanetGhost {

    static final int LATITUDE_BANDS = 16;
    static final int LONGITUDE_BANDS = 24;
    static final float AMBIENT_LIGHT = 0.25f;
    static final float LIGHT_HEIGHT = 0.6f;
    static final float VISIBLE_TEXTURE_START = 0.25f;
    static final float VISIBLE_TEXTURE_SHARE = 0.5f;
    private static final SpriteCache TEXTURES = new SpriteCache(PhasedPlanetGhost.class);

    private final SpriteAPI texture;

    private PhasedPlanetGhost(SpriteAPI texture) {
        this.texture = texture;
    }

    static PhasedPlanetGhost load(String texturePath) {
        SpriteAPI texture = TEXTURES.texture(texturePath);
        return texture == null ? null : new PhasedPlanetGhost(texture);
    }

    static float[] lightDirection(float towardsLightX, float towardsLightY, float[] into) {
        float length = (float) Math.sqrt(towardsLightX * towardsLightX + towardsLightY * towardsLightY);
        float x = length > 0f ? towardsLightX / length : 0f;
        float y = length > 0f ? towardsLightY / length : 0f;
        float z = length > 0f ? LIGHT_HEIGHT : 1f;
        float norm = (float) Math.sqrt(x * x + y * y + z * z);
        into[0] = x / norm;
        into[1] = y / norm;
        into[2] = z / norm;
        return into;
    }

    static float brightness(float[] normal, float[] light) {
        float facing = normal[0] * light[0] + normal[1] * light[1] + normal[2] * light[2];
        return AMBIENT_LIGHT + (1f - AMBIENT_LIGHT) * Math.max(0f, facing);
    }

    void render(float centreX, float centreY, float radius, float[] light, Color tint, float alpha, boolean additive) {
        if (alpha <= 0f || radius <= 0f) {
            return;
        }
        float red = tint.getRed() / 255f;
        float green = tint.getGreen() / 255f;
        float blue = tint.getBlue() / 255f;
        try (GlScope scope = GlScope.textured(GL11.GL_SRC_ALPHA, additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA)) {
            texture.bindTexture();
            for (int band = 0; band < LATITUDE_BANDS; band++) {
                double lowerLatitude = Math.PI * band / LATITUDE_BANDS - Math.PI / 2;
                double upperLatitude = Math.PI * (band + 1) / LATITUDE_BANDS - Math.PI / 2;
                GL11.glBegin(GL11.GL_QUAD_STRIP);
                for (int step = 0; step <= LONGITUDE_BANDS; step++) {
                    double longitude = Math.PI * step / LONGITUDE_BANDS - Math.PI / 2;
                    float textureX = texture.getTexX() + texture.getTexWidth() * (VISIBLE_TEXTURE_START + VISIBLE_TEXTURE_SHARE * step / LONGITUDE_BANDS);
                    vertex(centreX, centreY, radius, upperLatitude, longitude, textureX, (band + 1f) / LATITUDE_BANDS, light, red, green, blue, alpha);
                    vertex(centreX, centreY, radius, lowerLatitude, longitude, textureX, (float) band / LATITUDE_BANDS, light, red, green, blue, alpha);
                }
                GL11.glEnd();
            }
        }
    }

    private void vertex(float centreX, float centreY, float radius, double latitude, double longitude, float textureX, float latitudeShare,
                        float[] light, float red, float green, float blue, float alpha) {
        float[] normal = {(float) (Math.cos(latitude) * Math.sin(longitude)), (float) Math.sin(latitude),
                (float) (Math.cos(latitude) * Math.cos(longitude))};
        float lit = brightness(normal, light);
        GL11.glColor4f(red * lit, green * lit, blue * lit, alpha);
        GL11.glTexCoord2f(textureX, texture.getTexY() + texture.getTexHeight() * latitudeShare);
        GL11.glVertex2f(centreX + normal[0] * radius, centreY + normal[1] * radius);
    }
}
