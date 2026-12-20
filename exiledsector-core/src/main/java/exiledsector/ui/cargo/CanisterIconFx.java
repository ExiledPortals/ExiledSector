package exiledsector.ui.cargo;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.Seeds;
import exiledsector.items.crafting.material.MaterialTier;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.HoloShapes;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

public final class CanisterIconFx {

    static final float DESIGN_SIZE = 80f;
    static final float WINDOW_LEFT = 42f;
    static final float WINDOW_RIGHT = 49f;
    static final float WINDOW_TOP = 34f;
    static final float WINDOW_BOTTOM = 57f;
    static final float MAX_SURFACE_DROP = 4.5f;
    private static final float WINDOW_CENTRE_X = (WINDOW_LEFT + WINDOW_RIGHT) / 2f;
    private static final float WINDOW_CENTRE_Y = (WINDOW_TOP + WINDOW_BOTTOM) / 2f;
    private static final float CAP_X = 39.5f;
    private static final float CAP_Y = 8f;
    private static final int[][] TOP_LIGHT_ROWS = {{29, 28, 29}, {30, 28, 31}, {31, 28, 31}, {32, 30, 31}, {33, 31, 32}};
    private static final int[][] BOTTOM_LIGHT_ROWS = {{58, 28, 29}, {59, 28, 32}, {60, 28, 31}, {61, 30, 31}};
    private static final float TOP_LIGHT_X = 30.5f;
    private static final float TOP_LIGHT_Y = 31.5f;
    private static final float BOTTOM_LIGHT_X = 30.5f;
    private static final float BOTTOM_LIGHT_Y = 60f;
    private static final float PHASE_SPREAD = 10f;
    private static final float BRACKET_ARM = 0.26f;
    private static final float BRACKET_ALPHA = 0.85f;
    private static final float SPILL_RADIUS = 26f;
    private static final float SPILL_CORE_RADIUS = 9f;
    private static final float SPILL_SHARE = 0.45f;
    private static final float SPILL_CORE_SHARE = 0.55f;
    private static final float BREATH_SPEED = 1.7f;
    private static final float BREATH_DEPTH = 0.22f;
    private static final float HEARTBEAT_FLOOR = 0.6f;
    private static final float FLICKER_STEP_SECONDS = 0.09f;
    private static final float FLICKER_CHANCE = 0.18f;
    private static final float SLOSH_REST = 1.6f;
    private static final float FERAL_SLOSH_STEP_SECONDS = 0.35f;
    private static final float FERAL_SLOSH = 1.4f;
    private static final float HEADSPACE_SHADE = 0.16f;
    private static final float HEADSPACE_ALPHA = 0.84f;
    private static final int[] NANITE_COUNTS = {5, 7, 9, 10};
    private static final float[] RISE_SPEEDS = {0.22f, 0.3f, 0.38f, 0.42f};
    private static final float NANITE_SHADE = 0.22f;
    private static final float FERAL_SHADE = 0.12f;
    private static final float NANITE_SIZE = 0.7f;
    private static final float FERAL_JITTER_SECONDS = 0.07f;
    private static final float SPLIT_RATE = 0.5f;
    private static final float SPLIT_WIDTH = 0.22f;
    private static final float SCAN_PERIOD = 2.8f;
    private static final float SCAN_SECONDS = 1.1f;
    private static final float SCAN_ALPHA = 0.55f;
    private static final float SURFACE_ALPHA = 0.55f;
    private static final float[] BLINK_PERIODS = {2.2f, 1.5f, 1f, 0.8f};
    private static final float BLINK_ON_SECONDS = 0.35f;
    private static final float SPLIT_BLINK_ON_SECONDS = 0.3f;
    private static final float FERAL_BLINK_STEP_SECONDS = 0.12f;
    private static final float FERAL_BLINK_CHANCE = 0.3f;
    private static final float LIGHT_ALPHA = 0.85f;
    private static final float LIGHT_HALO_RADIUS = 5f;
    private static final float LIGHT_HALO_ALPHA = 0.35f;
    private static final int VENT_SPECKS = 14;
    private static final float VENT_SPREAD = 22f;
    private static final float VENT_RISE = 12f;
    private static final float VENT_FLASH_ALPHA = 0.7f;
    private static final float VENT_PUFF_ALPHA = 0.35f;
    private static final float GLINT_SECONDS = 0.9f;
    private static final float GLINT_PERIOD = 5.2f;
    private static final float PRISMATIC_GLINT_PERIOD = 3.4f;
    private static final float GLINT_ALPHA = 0.4f;
    private static final float PRISMATIC_GLINT_ALPHA = 0.55f;
    private static final float GLINT_BAND = 0.12f;
    private static final float GLINT_SLANT = 0.25f;
    private static final int GLINT_COLUMNS = 20;
    private static final int GLINT_ROWS = 8;
    private static final CanisterFrame FRAME = new CanisterFrame();

    private CanisterIconFx() {
    }

    static void render(CanisterLook canister, SpriteCache sprites, String iconPath, CargoIconLook look, float x, float y, float w, float h,
                       float alphaMult, int phaseSeed, float burstAge) {
        ItemAnimationSetting.Mode mode = ItemAnimationSetting.mode();
        float size = Math.min(w, h);
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        float iconSize = size * CargoIconFx.ICON_INSET;
        if (mode == ItemAnimationSetting.Mode.OFF) {
            CargoIconFx.drawIcon(sprites, iconPath, cx, cy, iconSize, alphaMult);
            return;
        }
        boolean full = mode == ItemAnimationSetting.Mode.FULL;
        float t = IconFxClock.phasedSeconds(phaseSeed, PHASE_SPREAD);
        CanisterFrame frame = FRAME.place(cx - iconSize / 2f, cy + iconSize / 2f, iconSize / DESIGN_SIZE, look.color(), alphaMult);
        float light = full ? lightLevel(canister, t, phaseSeed) : 1f;
        try (GlScope scope = GlScope.flat().additive()) {
            drawSpill(frame, look.glow() * light);
        }
        CargoIconFx.drawIcon(sprites, iconPath, cx, cy, iconSize, alphaMult);
        if (look.framed()) {
            float half = size / 2f;
            try (GlScope scope = GlScope.flat()) {
                HoloShapes.brackets(cx, cy, half - 1.5f, half * BRACKET_ARM, look.color(), BRACKET_ALPHA * alphaMult);
            }
        }
        if (!full) {
            return;
        }
        float surface = WINDOW_TOP + surfaceDrop(canister.nanites(), t, phaseSeed);
        try (GlScope scope = GlScope.flat()) {
            drawHeadspace(frame, surface);
            drawNanites(frame, canister, surface, t, phaseSeed);
        }
        try (GlScope scope = GlScope.flat().additive()) {
            drawFluidLight(frame, canister, surface, t, phaseSeed, light);
            if (canister.tier().compareTo(MaterialTier.RARE) >= 0) {
                drawLevelScan(frame, surface, t);
            }
            drawSurfaceLine(frame, surface);
            drawStatusLights(frame, canister, t, phaseSeed);
            if (burstAge >= 0f && burstAge < CargoIconFx.BURST_SECONDS) {
                drawVent(frame, burstAge / CargoIconFx.BURST_SECONDS, phaseSeed);
            }
        }
        if (canister.tier().compareTo(MaterialTier.UNIQUE) >= 0) {
            drawGlint(sprites.sprite(iconPath), frame, canister.tier() == MaterialTier.MYTHIC, t);
        }
    }

    static float lightLevel(CanisterLook canister, float t, int seed) {
        float level = canister.tier().compareTo(MaterialTier.UNIQUE) >= 0
                ? HEARTBEAT_FLOOR + (1f - HEARTBEAT_FLOOR) * CargoIconFx.heartbeat(t)
                : 1f - BREATH_DEPTH * Fade.pulse(t * BREATH_SPEED);
        return canister.nanites() == CanisterNanites.FERAL ? level * flicker(t, seed) : level;
    }

    static float flicker(float t, int seed) {
        int step = (int) (t / FLICKER_STEP_SECONDS);
        if (Seeds.splitMixUnit(seed, 211, step) >= FLICKER_CHANCE) {
            return 1f;
        }
        return 0.25f + 0.4f * Seeds.splitMixUnit(seed, 223, step);
    }

    static float surfaceDrop(CanisterNanites nanites, float t, int seed) {
        float drop = SLOSH_REST + 1.1f * (float) Math.sin(t * 1.3f) + 0.5f * (float) Math.sin(t * 2.9f + 1f);
        if (nanites == CanisterNanites.FERAL) {
            int step = (int) (t / FERAL_SLOSH_STEP_SECONDS);
            drop += (Seeds.splitMixUnit(seed, 307, step) * 2f - 1f) * FERAL_SLOSH;
        }
        return Math.max(0f, Math.min(MAX_SURFACE_DROP, drop));
    }

    static float blinkPeriod(MaterialTier tier) {
        return BLINK_PERIODS[tier.ordinal()];
    }

    static float blink(float t, float period, float onSeconds, float offset) {
        float cycle = Fade.cycle(t + offset, period) * period;
        return cycle >= onSeconds ? 0f : (float) Math.sin(cycle / onSeconds * Math.PI);
    }

    private static void drawSpill(CanisterFrame frame, float strength) {
        float centreX = frame.x(WINDOW_CENTRE_X);
        float centreY = frame.y(WINDOW_CENTRE_Y);
        float alpha = strength * frame.alphaMult;
        HoloShapes.radialGlow(centreX, centreY, 0f, SPILL_CORE_RADIUS * frame.pixel, frame.color, alpha * SPILL_CORE_SHARE);
        HoloShapes.radialGlow(centreX, centreY, 0f, SPILL_RADIUS * frame.pixel, frame.color, alpha * SPILL_SHARE);
    }

    private static void drawHeadspace(CanisterFrame frame, float surface) {
        if (surface - WINDOW_TOP < 0.01f) {
            return;
        }
        GL11.glColor4f(frame.red * HEADSPACE_SHADE, frame.green * HEADSPACE_SHADE, frame.blue * HEADSPACE_SHADE, HEADSPACE_ALPHA * frame.alphaMult);
        GL11.glBegin(GL11.GL_QUADS);
        quad(frame, WINDOW_LEFT, WINDOW_TOP, WINDOW_RIGHT, surface);
        GL11.glEnd();
    }

    private static void drawNanites(CanisterFrame frame, CanisterLook canister, float surface, float t, int seed) {
        CanisterNanites nanites = canister.nanites();
        float shade = nanites == CanisterNanites.FERAL ? FERAL_SHADE : NANITE_SHADE;
        float red = frame.red * shade;
        float green = frame.green * shade;
        float blue = frame.blue * shade;
        float halfSize = Math.max(1f, NANITE_SIZE * frame.pixel) / frame.pixel;
        float width = WINDOW_RIGHT - WINDOW_LEFT;
        float height = WINDOW_BOTTOM - surface;
        float centreX = (WINDOW_LEFT + WINDOW_RIGHT) / 2f;
        float centreY = (surface + WINDOW_BOTTOM) / 2f;
        int count = NANITE_COUNTS[canister.tier().ordinal()];
        float riseSpeed = RISE_SPEEDS[canister.tier().ordinal()];
        int jitterStep = (int) (t / FERAL_JITTER_SECONDS);
        GL11.glBegin(GL11.GL_QUADS);
        for (int index = 0; index < count; index++) {
            if (nanites == CanisterNanites.FROZEN) {
                float lock = 0.7f + 0.3f * (float) Math.sin(t * 2f - index * 0.6f);
                speck(frame, centreX, surface + height * (index + 0.5f) / count, halfSize, surface, red, green, blue, lock);
                continue;
            }
            if (nanites == CanisterNanites.SWIRLING) {
                float angle = Seeds.splitMixUnit(seed, 601, index) * HoloShapes.TWO_PI + t * (1.4f + 0.8f * Seeds.splitMixUnit(seed, 607, index));
                float swirlX = centreX + (float) Math.cos(angle) * width * (0.18f + 0.2f * Seeds.splitMixUnit(seed, 613, index));
                float swirlY = centreY + (float) Math.sin(angle) * height * (0.12f + 0.3f * Seeds.splitMixUnit(seed, 617, index));
                speck(frame, swirlX, swirlY, halfSize, surface, red, green, blue, 0.6f + 0.4f * (float) Math.cos(angle));
                continue;
            }
            float speed = riseSpeed * (0.7f + 0.6f * Seeds.splitMixUnit(seed, 101, index));
            float progress = (t * speed + Seeds.splitMixUnit(seed, 103, index)) % 1f;
            float riseX = WINDOW_LEFT + halfSize + Seeds.splitMixUnit(seed, 107, index) * (width - 2f * halfSize)
                    + (float) Math.sin(t * 2.3f + index * 1.7f) * width * 0.12f;
            float riseY = WINDOW_BOTTOM - progress * height;
            float alpha = (float) Math.sin(progress * Math.PI) * (0.65f + 0.35f * (float) Math.sin(t * 4f + index));
            switch (nanites) {
                case FERAL -> {
                    riseX += (Seeds.splitMixUnit(seed, 109 + index, jitterStep) * 2f - 1f) * width * 0.25f;
                    riseY += (Seeds.splitMixUnit(seed, 113 + index, jitterStep) * 2f - 1f) * height * 0.06f;
                    alpha *= 0.4f + 0.6f * Seeds.splitMixUnit(seed, 127 + index, jitterStep);
                    speck(frame, riseX, riseY, halfSize, surface, red, green, blue, alpha);
                }
                case SPLITTING -> {
                    float split = (float) Math.sin(((t * SPLIT_RATE + Seeds.splitMixUnit(seed, 131, index)) % 1f) * Math.PI) * width * SPLIT_WIDTH;
                    speck(frame, riseX - split, riseY, halfSize, surface, red, green, blue, alpha);
                    speck(frame, riseX + split, riseY, halfSize, surface, red, green, blue, alpha);
                }
                case SHIFTING -> {
                    int rgb = Color.HSBtoRGB(0.08f + progress * 0.85f, 0.95f, 0.5f);
                    speck(frame, riseX, riseY, halfSize, surface, ((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f,
                            Math.min(1f, alpha * 1.3f));
                }
                default -> speck(frame, riseX, riseY, halfSize, surface, red, green, blue, alpha);
            }
        }
        GL11.glEnd();
    }

    private static void speck(CanisterFrame frame, float spriteX, float spriteY, float halfSize, float surface, float red, float green,
                              float blue, float alpha) {
        float clampedX = clamp(spriteX, WINDOW_LEFT + halfSize, WINDOW_RIGHT - halfSize);
        float clampedY = clamp(spriteY, surface + halfSize, WINDOW_BOTTOM - halfSize);
        GL11.glColor4f(red, green, blue, Math.max(0f, Math.min(1f, alpha)) * frame.alphaMult);
        quad(frame, clampedX - halfSize, clampedY - halfSize, clampedX + halfSize, clampedY + halfSize);
    }

    private static float clamp(float value, float low, float high) {
        return low > high ? (low + high) / 2f : Math.max(low, Math.min(high, value));
    }

    private static void drawFluidLight(CanisterFrame frame, CanisterLook canister, float surface, float t, int seed, float light) {
        float alpha;
        if (canister.nanites() == CanisterNanites.FERAL) {
            alpha = 0.12f * (1f - flicker(t, seed));
        } else if (canister.tier().compareTo(MaterialTier.UNIQUE) >= 0) {
            alpha = 0.28f * CargoIconFx.heartbeat(t);
        } else {
            alpha = 0.08f * light;
        }
        if (alpha <= 0.005f) {
            return;
        }
        GL11.glColor4f(frame.red, frame.green, frame.blue, alpha * frame.alphaMult);
        GL11.glBegin(GL11.GL_QUADS);
        quad(frame, WINDOW_LEFT, surface, WINDOW_RIGHT, WINDOW_BOTTOM);
        GL11.glEnd();
    }

    private static void drawLevelScan(CanisterFrame frame, float surface, float t) {
        float cycle = t % SCAN_PERIOD;
        if (cycle >= SCAN_SECONDS) {
            return;
        }
        float progress = cycle / SCAN_SECONDS;
        float height = WINDOW_BOTTOM - surface;
        float scanY = WINDOW_BOTTOM - progress * height;
        float band = Math.max(2f / frame.pixel, height * 0.12f);
        float alpha = SCAN_ALPHA * (float) Math.sin(progress * Math.PI) * frame.alphaMult;
        float bandTop = Math.max(surface, scanY - band);
        float bandBottom = Math.min(WINDOW_BOTTOM, scanY + band);
        GL11.glBegin(GL11.GL_QUADS);
        scanEdge(frame, bandTop);
        scanCentre(frame, scanY, alpha);
        scanCentre(frame, scanY, alpha);
        scanEdge(frame, bandBottom);
        GL11.glEnd();
    }

    private static void scanEdge(CanisterFrame frame, float spriteY) {
        GL11.glColor4f(frame.red, frame.green, frame.blue, 0f);
        GL11.glVertex2f(frame.x(WINDOW_LEFT), frame.y(spriteY));
        GL11.glVertex2f(frame.x(WINDOW_RIGHT), frame.y(spriteY));
    }

    private static void scanCentre(CanisterFrame frame, float spriteY, float alpha) {
        GL11.glColor4f(1f, 1f, 1f, alpha);
        GL11.glVertex2f(frame.x(WINDOW_RIGHT), frame.y(spriteY));
        GL11.glVertex2f(frame.x(WINDOW_LEFT), frame.y(spriteY));
    }

    private static void drawSurfaceLine(CanisterFrame frame, float surface) {
        float thickness = Math.max(1f / frame.pixel, 0.8f);
        GL11.glColor4f((frame.red + 1f) / 2f, (frame.green + 1f) / 2f, (frame.blue + 1f) / 2f, SURFACE_ALPHA * frame.alphaMult);
        GL11.glBegin(GL11.GL_QUADS);
        quad(frame, WINDOW_LEFT, surface, WINDOW_RIGHT, surface + thickness);
        GL11.glEnd();
    }

    private static void drawStatusLights(CanisterFrame frame, CanisterLook canister, float t, int seed) {
        float top;
        float bottom;
        switch (canister.nanites()) {
            case FERAL -> {
                int step = (int) (t / FERAL_BLINK_STEP_SECONDS);
                top = Seeds.splitMixUnit(seed, 401, step) < FERAL_BLINK_CHANCE ? 1f : 0f;
                bottom = Seeds.splitMixUnit(seed, 409, step) < FERAL_BLINK_CHANCE ? 1f : 0f;
            }
            case SPLITTING -> {
                float period = blinkPeriod(canister.tier());
                top = blink(t, period, SPLIT_BLINK_ON_SECONDS, 0f);
                bottom = blink(t, period, SPLIT_BLINK_ON_SECONDS, period / 2f);
            }
            default -> {
                top = blink(t, blinkPeriod(canister.tier()), BLINK_ON_SECONDS, 0f);
                bottom = top;
            }
        }
        drawLight(frame, TOP_LIGHT_ROWS, TOP_LIGHT_X, TOP_LIGHT_Y, top);
        drawLight(frame, BOTTOM_LIGHT_ROWS, BOTTOM_LIGHT_X, BOTTOM_LIGHT_Y, bottom);
    }

    private static void drawLight(CanisterFrame frame, int[][] rows, float centreX, float centreY, float level) {
        if (level <= 0.01f) {
            return;
        }
        GL11.glColor4f(frame.red, frame.green, frame.blue, LIGHT_ALPHA * level * frame.alphaMult);
        GL11.glBegin(GL11.GL_QUADS);
        for (int[] row : rows) {
            quad(frame, row[1], row[0], row[2] + 1f, row[0] + 1f);
        }
        GL11.glEnd();
        HoloShapes.radialGlow(frame.x(centreX), frame.y(centreY), 0f, LIGHT_HALO_RADIUS * frame.pixel, frame.color,
                LIGHT_HALO_ALPHA * level * frame.alphaMult);
    }

    private static void drawVent(CanisterFrame frame, float progress, int seed) {
        float remaining = 1f - progress;
        float eased = 1f - remaining * remaining;
        GL11.glColor4f(0.4f * frame.red + 0.6f, 0.4f * frame.green + 0.6f, 0.4f * frame.blue + 0.6f,
                VENT_FLASH_ALPHA * remaining * remaining * frame.alphaMult);
        GL11.glBegin(GL11.GL_QUADS);
        quad(frame, WINDOW_LEFT, WINDOW_TOP, WINDOW_RIGHT, WINDOW_BOTTOM);
        float halfSize = (1.1f + 0.6f * remaining) / frame.pixel;
        for (int index = 0; index < VENT_SPECKS; index++) {
            float spread = (Seeds.splitMixUnit(seed, 503 + index, 0) * 2f - 1f) * 0.9f;
            float speed = 0.6f + 0.4f * Seeds.splitMixUnit(seed, 509 + index, 0);
            float speckX = CAP_X + spread * VENT_SPREAD * eased * speed;
            float speckY = CAP_Y - 3f - VENT_RISE * eased * speed + Math.abs(spread) * 5f * eased;
            float alpha = remaining * (0.6f + 0.4f * Seeds.splitMixUnit(seed, 521 + index, 0));
            GL11.glColor4f(0.55f * frame.red + 0.45f, 0.55f * frame.green + 0.45f, 0.55f * frame.blue + 0.45f, alpha * frame.alphaMult);
            quad(frame, speckX - halfSize, speckY - halfSize, speckX + halfSize, speckY + halfSize);
        }
        GL11.glEnd();
        HoloShapes.radialGlow(frame.x(CAP_X), frame.y(CAP_Y - 4f), 0f, (6f + 14f * progress) * frame.pixel, frame.color,
                VENT_PUFF_ALPHA * remaining * frame.alphaMult);
    }

    private static void drawGlint(SpriteAPI sprite, CanisterFrame frame, boolean prismatic, float t) {
        if (sprite == null) {
            return;
        }
        float cycle = t % (prismatic ? PRISMATIC_GLINT_PERIOD : GLINT_PERIOD);
        if (cycle >= GLINT_SECONDS) {
            return;
        }
        float progress = cycle / GLINT_SECONDS;
        frame.glint(-0.3f + 1.6f * progress, (prismatic ? PRISMATIC_GLINT_ALPHA : GLINT_ALPHA) * (float) Math.sin(progress * Math.PI), prismatic, t,
                sprite);
        try (GlScope scope = GlScope.textured(GL11.GL_SRC_ALPHA, GL11.GL_ONE)) {
            sprite.bindTexture();
            GL11.glBegin(GL11.GL_QUADS);
            for (int column = 0; column < GLINT_COLUMNS; column++) {
                float left = column / (float) GLINT_COLUMNS;
                float right = (column + 1) / (float) GLINT_COLUMNS;
                for (int row = 0; row < GLINT_ROWS; row++) {
                    float top = row / (float) GLINT_ROWS;
                    float bottom = (row + 1) / (float) GLINT_ROWS;
                    if (frame.glintMisses(left, top, right, bottom)) {
                        continue;
                    }
                    glintVertex(frame, left, top);
                    glintVertex(frame, right, top);
                    glintVertex(frame, right, bottom);
                    glintVertex(frame, left, bottom);
                }
            }
            GL11.glEnd();
        }
    }

    private static void glintVertex(CanisterFrame frame, float across, float down) {
        float falloff = Math.max(0f, 1f - Math.abs(across * (1f - GLINT_SLANT) + down * GLINT_SLANT - frame.glintCentre) / GLINT_BAND);
        float alpha = frame.glintStrength * falloff * frame.alphaMult;
        if (frame.prismaticGlint) {
            int rgb = Color.HSBtoRGB(0.5f + down * 0.35f + frame.glintSeconds * 0.15f, 0.45f, 1f);
            GL11.glColor4f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, alpha);
        } else {
            GL11.glColor4f(1f, 0.98f, 0.94f, alpha);
        }
        GL11.glTexCoord2f(frame.textureLeft + across * frame.textureWidth, frame.textureBottom + (1f - down) * frame.textureHeight);
        GL11.glVertex2f(frame.x(across * DESIGN_SIZE), frame.y(down * DESIGN_SIZE));
    }

    private static void quad(CanisterFrame frame, float left, float top, float right, float bottom) {
        GL11.glVertex2f(frame.x(left), frame.y(bottom));
        GL11.glVertex2f(frame.x(right), frame.y(bottom));
        GL11.glVertex2f(frame.x(right), frame.y(top));
        GL11.glVertex2f(frame.x(left), frame.y(top));
    }

    private static final class CanisterFrame {

        private float left;
        private float top;
        private float pixel;
        private Color color;
        private float red;
        private float green;
        private float blue;
        private float alphaMult;
        private float glintCentre;
        private float glintStrength;
        private boolean prismaticGlint;
        private float glintSeconds;
        private float textureLeft;
        private float textureBottom;
        private float textureWidth;
        private float textureHeight;

        CanisterFrame place(float iconLeft, float iconTop, float spritePixel, Color tint, float alpha) {
            left = iconLeft;
            top = iconTop;
            pixel = spritePixel;
            color = tint;
            red = tint.getRed() / 255f;
            green = tint.getGreen() / 255f;
            blue = tint.getBlue() / 255f;
            alphaMult = alpha;
            return this;
        }

        void glint(float centre, float strength, boolean prismatic, float seconds, SpriteAPI sprite) {
            glintCentre = centre;
            glintStrength = strength;
            prismaticGlint = prismatic;
            glintSeconds = seconds;
            textureLeft = sprite.getTexX();
            textureBottom = sprite.getTexY();
            textureWidth = sprite.getTexWidth();
            textureHeight = sprite.getTexHeight();
        }

        boolean glintMisses(float acrossFrom, float downFrom, float acrossTo, float downTo) {
            float nearest = acrossFrom * (1f - GLINT_SLANT) + downFrom * GLINT_SLANT;
            float farthest = acrossTo * (1f - GLINT_SLANT) + downTo * GLINT_SLANT;
            return farthest < glintCentre - GLINT_BAND || nearest > glintCentre + GLINT_BAND;
        }

        float x(float spriteX) {
            return left + spriteX * pixel;
        }

        float y(float spriteY) {
            return top - spriteY * pixel;
        }
    }
}
