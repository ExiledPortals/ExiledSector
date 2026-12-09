package exiledsector.ui.node;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UnitCircle;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BeamStroke {

    public record Style(String fringeTexture, String coreTexture, float fringeWidth, float coreWidth, float tileLengthPerWidth, float scrollSpeed) {
    }

    public record Envelope(float startRamp, float endRamp, float endShare, float endShift) {

        public static final Envelope NONE = new Envelope(0f, 0f, 1f);

        public Envelope(float startRamp, float endRamp, float endShare) {
            this(startRamp, endRamp, endShare, 0f);
        }

        public Envelope withEndShift(float shift) {
            return new Envelope(startRamp, endRamp, endShare, shift);
        }

        public float shift(float distance, float length) {
            float ramp = Math.min(endRamp, length / 2f);
            return ramp > 0f ? endShift * smoothStep((distance - length + ramp) / ramp) : 0f;
        }

        public float shiftSlope(float distance, float length) {
            float ramp = Math.min(endRamp, length / 2f);
            return ramp > 0f ? endShift * smoothStepSlope((distance - length + ramp) / ramp) / ramp : 0f;
        }

        public float share(float distance, float length) {
            return startShare(distance, length) * endShare(distance, length);
        }

        public float slope(float distance, float length) {
            return startSlope(distance, length) * endShare(distance, length) + startShare(distance, length) * endSlope(distance, length);
        }

        private float startShare(float distance, float length) {
            float ramp = Math.min(startRamp, length / 2f);
            return ramp > 0f ? smoothStep(distance / ramp) : 1f;
        }

        private float startSlope(float distance, float length) {
            float ramp = Math.min(startRamp, length / 2f);
            return ramp > 0f ? smoothStepSlope(distance / ramp) / ramp : 0f;
        }

        private float endShare(float distance, float length) {
            float ramp = Math.min(endRamp, length / 2f);
            return ramp > 0f ? 1f - (1f - endShare) * smoothStep((distance - length + ramp) / ramp) : 1f;
        }

        private float endSlope(float distance, float length) {
            float ramp = Math.min(endRamp, length / 2f);
            return ramp > 0f ? -(1f - endShare) * smoothStepSlope((distance - length + ramp) / ramp) / ramp : 0f;
        }

        private static float smoothStep(float progress) {
            float clamped = Fade.unit(progress);
            return clamped * clamped * (3f - 2f * clamped);
        }

        private static float smoothStepSlope(float progress) {
            return progress <= 0f || progress >= 1f ? 0f : 6f * progress * (1f - progress);
        }
    }

    public record Helix(float amplitude, float wavelength, float phase, float backShade, float backWidth, Envelope envelope) {

        public Helix(float amplitude, float wavelength, float phase, float backShade, float backWidth) {
            this(amplitude, wavelength, phase, backShade, backWidth, Envelope.NONE);
        }

        public float offset(float distance) {
            return amplitude * (float) Math.sin(angle(distance));
        }

        public float slope(float distance) {
            return amplitude * 2f * (float) Math.PI / wavelength * depth(distance);
        }

        public float depth(float distance) {
            return (float) Math.cos(angle(distance));
        }

        public float shade(float distance) {
            return backShade + (1f - backShade) * (depth(distance) + 1f) / 2f;
        }

        public float width(float distance) {
            return backWidth + (1f - backWidth) * (depth(distance) + 1f) / 2f;
        }

        private double angle(float distance) {
            return 2.0 * Math.PI * distance / wavelength + phase;
        }
    }

    public record Look(Color fringe, Color core, float fringeAlpha, float coreAlpha) {

        public Look fringeOnly() {
            return new Look(fringe, core, fringeAlpha, 0f);
        }

        public Look coreOnly() {
            return new Look(fringe, core, 0f, coreAlpha);
        }
    }

    static final float RING_PIECE_LENGTH = 8f;
    static final int MIN_RING_PIECES = 12;
    static final int MAX_RING_PIECES = 45;
    static final float MIN_PIECE = 0.5f;
    static final float TILE_EPSILON = 0.001f;
    static final float HELIX_PIECES_PER_WAVE = 6f;
    static final float TAPER_PIECES = 8f;
    static final float CURVE_PIECES = 16f;
    static final int CURVE_SAMPLES = 32;
    private static final int FLOATS_PER_VERTEX = 8;

    private interface Path {

        float length();

        void at(float distance, float[] out);

        default float shade(float distance) {
            return 1f;
        }
    }

    private final SpriteCache spriteCache = new SpriteCache(BeamStroke.class);
    private final float[] point = new float[4];
    private final float[] nextPoint = new float[4];
    private final LinePath linePath = new LinePath();
    private final RingPath ringPath = new RingPath();
    private final HelixPath helixPath = new HelixPath();
    private final TaperedPath taperedPath = new TaperedPath();
    private final CurvePath curvePath = new CurvePath();
    private final Map<String, QuadBuffer> pending = new LinkedHashMap<>();

    public void addLine(float fromX, float fromY, float toX, float toY, float distanceOffset, Style style, Look look, float startAlpha, float endAlpha,
                        float elapsedSeconds, float widthScale) {
        linePath.set(fromX, fromY, toX, toY);
        if (!drawable(linePath.length()) || (startAlpha <= 0f && endAlpha <= 0f)) {
            return;
        }
        stroke(linePath, style, look, startAlpha, endAlpha, elapsedSeconds, widthScale, 0f, distanceOffset);
    }

    public void addTaperedLine(float fromX, float fromY, float toX, float toY, float distanceOffset, Style style, Look look, float startAlpha,
                               float endAlpha, float elapsedSeconds, float startWidthScale, float endWidthScale) {
        float meanWidthScale = (startWidthScale + endWidthScale) / 2f;
        if (Float.compare(startWidthScale, endWidthScale) == 0 || meanWidthScale <= 0f) {
            addLine(fromX, fromY, toX, toY, distanceOffset, style, look, startAlpha, endAlpha, elapsedSeconds, startWidthScale);
            return;
        }
        linePath.set(fromX, fromY, toX, toY);
        if (!drawable(linePath.length()) || (startAlpha <= 0f && endAlpha <= 0f)) {
            return;
        }
        taperedPath.set(linePath, startWidthScale / meanWidthScale, endWidthScale / meanWidthScale);
        stroke(taperedPath, style, look, startAlpha, endAlpha, elapsedSeconds, meanWidthScale, linePath.length() / TAPER_PIECES, distanceOffset);
    }

    public void addTaperedCurve(float fromX, float fromY, float controlX, float controlY, float toX, float toY, float startTrim, float endTrim,
                                Style style, Look look, float startAlpha, float endAlpha, float elapsedSeconds, float startWidthScale,
                                float endWidthScale) {
        float meanWidthScale = (startWidthScale + endWidthScale) / 2f;
        curvePath.set(fromX, fromY, controlX, controlY, toX, toY, startTrim, endTrim);
        if (meanWidthScale <= 0f || !drawable(curvePath.length()) || (startAlpha <= 0f && endAlpha <= 0f)) {
            return;
        }
        taperedPath.set(curvePath, startWidthScale / meanWidthScale, endWidthScale / meanWidthScale);
        stroke(taperedPath, style, look, startAlpha, endAlpha, elapsedSeconds, meanWidthScale, curvePath.length() / CURVE_PIECES, 0f);
    }

    public void addHelix(float fromX, float fromY, float toX, float toY, float distanceOffset, Helix helix, Style style, Look look,
                         float startAlpha, float endAlpha, float elapsedSeconds, float widthScale) {
        linePath.set(fromX, fromY, toX, toY);
        if (!drawable(linePath.length()) || (startAlpha <= 0f && endAlpha <= 0f)) {
            return;
        }
        helixPath.set(linePath, helix, distanceOffset);
        stroke(helixPath, style, look, startAlpha, endAlpha, elapsedSeconds, widthScale, helix.wavelength() / HELIX_PIECES_PER_WAVE, distanceOffset);
    }

    public void addSprite(String texturePath, float centreX, float centreY, float size, Color colour, float alpha) {
        SpriteAPI texture = spriteCache.texture(texturePath);
        if (texture == null || size <= 0f || alpha <= 0f) {
            return;
        }
        QuadBuffer buffer = pending.computeIfAbsent(texturePath, key -> new QuadBuffer());
        float half = size / 2f;
        float textureWidth = texture.getTextureWidth();
        float textureHeight = texture.getTextureHeight();
        float red = colour.getRed() / 255f;
        float green = colour.getGreen() / 255f;
        float blue = colour.getBlue() / 255f;
        buffer.corner(centreX - half, centreY - half, 0f, 0f, red, green, blue, alpha);
        buffer.corner(centreX + half, centreY - half, textureWidth, 0f, red, green, blue, alpha);
        buffer.corner(centreX + half, centreY + half, textureWidth, textureHeight, red, green, blue, alpha);
        buffer.corner(centreX - half, centreY + half, 0f, textureHeight, red, green, blue, alpha);
    }

    public void addRing(float cx, float cy, float radius, float[] outlineRadii, Style style, Look look, float alpha, float elapsedSeconds,
                        float widthScale) {
        if (!drawable(radius) || alpha <= 0f) {
            return;
        }
        ringPath.set(cx, cy, radius, outlineRadii);
        stroke(ringPath, style, look, alpha, alpha, elapsedSeconds, widthScale, ringPiece(ringPath.length()), 0f);
    }

    public void flush() {
        for (Map.Entry<String, QuadBuffer> entry : pending.entrySet()) {
            QuadBuffer buffer = entry.getValue();
            if (buffer.vertexCount == 0) {
                continue;
            }
            SpriteAPI texture = spriteCache.texture(entry.getKey());
            if (texture != null) {
                buffer.draw(texture);
            }
            buffer.vertexCount = 0;
        }
    }

    private void stroke(Path path, Style style, Look look, float startAlpha, float endAlpha, float elapsedSeconds, float widthScale, float maxPiece,
                        float distanceOffset) {
        if (look.fringeAlpha() > 0f && look.fringe() != null) {
            layer(path, style.fringeTexture(), style.fringeWidth() * widthScale, style, look.fringe(), look.fringeAlpha(), startAlpha, endAlpha,
                    elapsedSeconds, widthScale, maxPiece, distanceOffset);
        }
        if (look.coreAlpha() > 0f && look.core() != null) {
            layer(path, style.coreTexture(), style.coreWidth() * widthScale, style, look.core(), look.coreAlpha(), startAlpha, endAlpha,
                    elapsedSeconds, widthScale, maxPiece, distanceOffset);
        }
    }

    private void layer(Path path, String texturePath, float width, Style style, Color colour, float layerAlpha, float startAlpha, float endAlpha,
                       float elapsedSeconds, float widthScale, float maxPiece, float distanceOffset) {
        SpriteAPI texture = spriteCache.texture(texturePath);
        if (texture == null || width <= 0f) {
            return;
        }
        QuadBuffer buffer = pending.computeIfAbsent(texturePath, key -> new QuadBuffer());
        float tile = Math.max(MIN_PIECE, style.fringeWidth() * widthScale * style.tileLengthPerWidth());
        float scroll = positiveModulo(elapsedSeconds * style.scrollSpeed() * widthScale + distanceOffset, tile);
        float length = path.length();
        float half = width / 2f;
        float textureWidth = texture.getTextureWidth();
        float textureHeight = texture.getTextureHeight();
        float red = colour.getRed() / 255f;
        float green = colour.getGreen() / 255f;
        float blue = colour.getBlue() / 255f;
        float start = 0f;
        while (start < length) {
            float tileStart = tileStart(start, tile, scroll);
            float end = pieceEnd(start, tileStart, length, tile, maxPiece);
            if (end <= start) {
                return;
            }
            float startU = (start - tileStart) / tile * textureWidth;
            float endU = (end - tileStart) / tile * textureWidth;
            path.at(start, point);
            path.at(end, nextPoint);
            float startShade = layerAlpha * Fade.lerp(startAlpha, endAlpha, start / length) * path.shade(start);
            float endShade = layerAlpha * Fade.lerp(startAlpha, endAlpha, end / length) * path.shade(end);
            buffer.vertex(point, half, startU, 0f, red, green, blue, startShade);
            buffer.vertex(nextPoint, half, endU, 0f, red, green, blue, endShade);
            buffer.vertex(nextPoint, -half, endU, textureHeight, red, green, blue, endShade);
            buffer.vertex(point, -half, startU, textureHeight, red, green, blue, startShade);
            start = end;
        }
    }

    private static boolean drawable(float size) {
        return size > MIN_PIECE && Float.isFinite(size);
    }

    static float ringPiece(float ringLength) {
        int pieces = Math.max(MIN_RING_PIECES, Math.min(MAX_RING_PIECES, Math.round(ringLength / RING_PIECE_LENGTH)));
        return ringLength / pieces;
    }

    static float tileStart(float start, float tile, float scroll) {
        float intoTile = positiveModulo(start + scroll, tile);
        float snap = Math.max(TILE_EPSILON, 4f * Math.ulp(Math.abs(start) + tile));
        return tile - intoTile < snap ? start : start - intoTile;
    }

    static float pieceEnd(float start, float tileStart, float length, float tile, float maxPiece) {
        float end = Math.min(length, tileStart + tile);
        return maxPiece > 0f ? Math.min(end, start + maxPiece) : end;
    }

    static float positiveModulo(float value, float modulus) {
        float result = value % modulus;
        return result < 0f ? result + modulus : result;
    }

    private static final class QuadBuffer {
        private float[] vertices = new float[FLOATS_PER_VERTEX * 256];
        private int vertexCount;

        void vertex(float[] at, float offset, float u, float v, float red, float green, float blue, float alpha) {
            corner(at[0] + at[2] * offset, at[1] + at[3] * offset, u, v, red, green, blue, alpha);
        }

        void corner(float x, float y, float u, float v, float red, float green, float blue, float alpha) {
            int index = vertexCount * FLOATS_PER_VERTEX;
            if (index + FLOATS_PER_VERTEX > vertices.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
            }
            vertices[index] = x;
            vertices[index + 1] = y;
            vertices[index + 2] = u;
            vertices[index + 3] = v;
            vertices[index + 4] = red;
            vertices[index + 5] = green;
            vertices[index + 6] = blue;
            vertices[index + 7] = alpha;
            vertexCount++;
        }

        void draw(SpriteAPI texture) {
            try (GlScope scope = GlScope.textured(GL11.GL_SRC_ALPHA, GL11.GL_ONE)) {
                texture.bindTexture();
                GL11.glBegin(GL11.GL_QUADS);
                for (int index = 0; index < vertexCount * FLOATS_PER_VERTEX; index += FLOATS_PER_VERTEX) {
                    GL11.glColor4f(vertices[index + 4], vertices[index + 5], vertices[index + 6], vertices[index + 7]);
                    GL11.glTexCoord2f(vertices[index + 2], vertices[index + 3]);
                    GL11.glVertex2f(vertices[index], vertices[index + 1]);
                }
                GL11.glEnd();
            }
        }
    }

    static final class LinePath implements Path {
        private float fromX;
        private float fromY;
        private float dirX;
        private float dirY;
        private float length;

        void set(float x1, float y1, float x2, float y2) {
            float dx = x2 - x1;
            float dy = y2 - y1;
            length = (float) Math.sqrt(dx * dx + dy * dy);
            fromX = x1;
            fromY = y1;
            dirX = length > 0f ? dx / length : 1f;
            dirY = length > 0f ? dy / length : 0f;
        }

        @Override
        public float length() {
            return length;
        }

        @Override
        public void at(float distance, float[] out) {
            out[0] = fromX + dirX * distance;
            out[1] = fromY + dirY * distance;
            out[2] = -dirY;
            out[3] = dirX;
        }
    }

    static final class CurvePath implements Path {
        private final float[] cumulative = new float[CURVE_SAMPLES + 1];
        private float fromX;
        private float fromY;
        private float controlX;
        private float controlY;
        private float toX;
        private float toY;
        private float startTrim;
        private float length;

        void set(float x1, float y1, float cx, float cy, float x2, float y2, float trimAtStart, float trimAtEnd) {
            fromX = x1;
            fromY = y1;
            controlX = cx;
            controlY = cy;
            toX = x2;
            toY = y2;
            float previousX = x1;
            float previousY = y1;
            for (int sample = 1; sample <= CURVE_SAMPLES; sample++) {
                float t = sample / (float) CURVE_SAMPLES;
                float x = curve(fromX, controlX, toX, t);
                float y = curve(fromY, controlY, toY, t);
                cumulative[sample] = cumulative[sample - 1] + (float) Math.sqrt((x - previousX) * (x - previousX) + (y - previousY) * (y - previousY));
                previousX = x;
                previousY = y;
            }
            startTrim = Math.max(0f, trimAtStart);
            length = Math.max(0f, cumulative[CURVE_SAMPLES] - startTrim - Math.max(0f, trimAtEnd));
        }

        @Override
        public float length() {
            return length;
        }

        @Override
        public void at(float distance, float[] out) {
            float t = parameterAt(startTrim + distance);
            out[0] = curve(fromX, controlX, toX, t);
            out[1] = curve(fromY, controlY, toY, t);
            float tangentX = slope(fromX, controlX, toX, t);
            float tangentY = slope(fromY, controlY, toY, t);
            float tangentLength = (float) Math.sqrt(tangentX * tangentX + tangentY * tangentY);
            if (tangentLength <= 0f) {
                tangentX = toX - fromX;
                tangentY = toY - fromY;
                tangentLength = Math.max(1e-6f, (float) Math.sqrt(tangentX * tangentX + tangentY * tangentY));
            }
            out[2] = -tangentY / tangentLength;
            out[3] = tangentX / tangentLength;
        }

        private float parameterAt(float arcLength) {
            if (arcLength <= 0f) {
                return 0f;
            }
            int sample = Arrays.binarySearch(cumulative, arcLength);
            if (sample >= 0) {
                return sample / (float) CURVE_SAMPLES;
            }
            int after = Math.min(CURVE_SAMPLES, -sample - 1);
            int before = after - 1;
            float span = cumulative[after] - cumulative[before];
            float fraction = span > 0f ? Math.min(1f, (arcLength - cumulative[before]) / span) : 0f;
            return (before + fraction) / CURVE_SAMPLES;
        }

        private static float curve(float from, float control, float to, float t) {
            float u = 1f - t;
            return u * u * from + 2f * u * t * control + t * t * to;
        }

        private static float slope(float from, float control, float to, float t) {
            return 2f * (1f - t) * (control - from) + 2f * t * (to - control);
        }
    }

    static final class TaperedPath implements Path {
        private Path base;
        private float startShare;
        private float endShare;

        void set(Path basePath, float startWidthShare, float endWidthShare) {
            base = basePath;
            startShare = startWidthShare;
            endShare = endWidthShare;
        }

        @Override
        public float length() {
            return base.length();
        }

        @Override
        public void at(float distance, float[] out) {
            base.at(distance, out);
            float length = base.length();
            float share = Fade.lerp(startShare, endShare, length > 0f ? distance / length : 0f);
            out[2] *= share;
            out[3] *= share;
        }
    }

    static final class HelixPath implements Path {
        private Path base;
        private Helix helix;
        private float distanceOffset;

        void set(Path basePath, Helix strand, float offset) {
            base = basePath;
            helix = strand;
            distanceOffset = offset;
        }

        @Override
        public float length() {
            return base.length();
        }

        @Override
        public void at(float distance, float[] out) {
            base.at(distance, out);
            float along = distanceOffset + distance;
            float length = base.length();
            float share = helix.envelope().share(distance, length);
            float offset = share * helix.offset(along) + helix.envelope().shift(distance, length);
            float slope = share * helix.slope(along) + helix.envelope().slope(distance, length) * helix.offset(along)
                    + helix.envelope().shiftSlope(distance, length);
            float normalX = out[2];
            float normalY = out[3];
            float width = helix.width(along) / (float) Math.sqrt(1f + slope * slope);
            out[0] += normalX * offset;
            out[1] += normalY * offset;
            out[2] = (normalX - normalY * slope) * width;
            out[3] = (normalY + normalX * slope) * width;
        }

        @Override
        public float shade(float distance) {
            return helix.shade(distanceOffset + distance);
        }
    }

    static final class RingPath implements Path {
        private float cx;
        private float cy;
        private float radius;
        private float[] outlineRadii;
        private float[] cumulative = new float[0];
        private float length;

        void set(float centreX, float centreY, float ringRadius, float[] radii) {
            cx = centreX;
            cy = centreY;
            radius = ringRadius;
            outlineRadii = radii;
            if (radii == null) {
                length = (float) (2.0 * Math.PI * radius);
                return;
            }
            UnitCircle circle = UnitCircle.of(radii.length);
            if (cumulative.length != radii.length + 1) {
                cumulative = new float[radii.length + 1];
            }
            for (int i = 0; i < radii.length; i++) {
                int next = (i + 1) % radii.length;
                float dx = (circle.cos(next) * radii[next] - circle.cos(i) * radii[i]) * radius;
                float dy = (circle.sin(next) * radii[next] - circle.sin(i) * radii[i]) * radius;
                cumulative[i + 1] = cumulative[i] + (float) Math.sqrt(dx * dx + dy * dy);
            }
            length = cumulative[radii.length];
        }

        @Override
        public float length() {
            return length;
        }

        @Override
        public void at(float distance, float[] out) {
            double angle;
            float pointRadius = radius;
            if (outlineRadii == null) {
                angle = distance / radius;
            } else {
                int samples = outlineRadii.length;
                int segment = 0;
                while (segment < samples - 1 && cumulative[segment + 1] < distance) {
                    segment++;
                }
                float segmentLength = cumulative[segment + 1] - cumulative[segment];
                float fraction = segmentLength > 0f ? Fade.unit((distance - cumulative[segment]) / segmentLength) : 0f;
                angle = (segment + fraction) * 2.0 * Math.PI / samples;
                pointRadius = radius * Fade.lerp(outlineRadii[segment], outlineRadii[(segment + 1) % samples], fraction);
            }
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            out[0] = cx + cos * pointRadius;
            out[1] = cy + sin * pointRadius;
            out[2] = cos;
            out[3] = sin;
        }
    }
}
