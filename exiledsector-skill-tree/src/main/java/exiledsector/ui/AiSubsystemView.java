package exiledsector.ui;

import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.Easing;
import exiledsector.skills.shiptree.AiSubsystemNodes;
import exiledsector.skills.SkillNode;
import exiledsector.ui.util.SpriteCache;
import exiledsector.ui.decoration.AiSubsystemOrbit;
import exiledsector.ui.util.ColorUtil;
import exiledsector.ui.util.SpriteDraw;
import exiledsector.ui.util.TexturedQuadBatch;

import java.awt.Color;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class AiSubsystemView {

    static final String SPRITE_PATH = "graphics/stations/station_side00.png";
    static final String PACKET_PATH = "graphics/fx/hit_glow.png";
    static final float INTEGRATION_NODE_SIZE = 300f;
    static final float HIT_SHARE = 0.45f;
    static final float SPIRAL_SECONDS = 0.9f;
    static final float SPIRAL_TURN_RADIANS = (float) (1.5 * Math.PI);
    static final float FIT_SHARE = 0.92f;
    static final float LAYOUT_MARGIN = 96f;
    static final float SETTLED = 0.001f;
    static final float VIEW_FADE_SECONDS = 0.3f;
    static final float SURROUNDING_DIM = 0.6f;
    static final float HUB_FRACTION = 0.70f;
    static final float SPINE_BOTTOM_FRACTION = 0.01f;
    static final float SPINE_TOP_FRACTION = 0.98f;
    static final float WAKE_SECONDS = 0.6f;
    static final float FLASH_SECONDS = 0.8f;
    private static final float HOVER_GLOW_ALPHA = 0.35f;
    private static final Color HOVER_GLOW = new Color(150, 210, 255);
    private static final Color DORMANT_TINT = new Color(140, 145, 160);
    private static final float HOLD_FILL_ALPHA = 0.5f;
    private static final float FRONT_WIDTH = 0.025f;
    private static final float BREATH_SECONDS = 3f;
    private static final float BREATH_BASE_ALPHA = 0.1f;
    private static final float BREATH_SWING_ALPHA = 0.08f;
    private static final float PULSE_PERIOD_SECONDS = 3f;
    private static final float PULSE_TRAVEL_SECONDS = 1.2f;
    private static final float PULSE_WIDTH = 0.04f;
    private static final float PULSE_ALPHA = 0.8f;
    private static final float FLASH_ALPHA = 0.9f;
    private static final int PACKETS = 3;
    private static final float PACKET_SECONDS = 4f;
    private static final float PACKET_SIZE_SHARE = 0.07f;
    private static final float DISC_HALF_WIDTH_SHARE = 0.27f;
    private static final float DISC_HALF_HEIGHT_SHARE = 0.05f;
    private static final float ANIMATION_LOOP_SECONDS = 600f;

    private final SkillNode integrationNode;
    private final List<SkillNode> subsystems;
    private final Map<SkillNode, Integer> slotByNode = new IdentityHashMap<>();
    private final AiSubsystemOrbit orbit;
    private final float ringReach;
    private final SpriteCache spriteCache = new SpriteCache(AiSubsystemView.class);
    private final TexturedQuadBatch glowQuads = new TexturedQuadBatch();
    private Color circuitColour;
    private Color shownTint = DORMANT_TINT;
    private float shownTintWake;
    private float animationSeconds;
    private float expansion;
    private float viewLevel;
    private boolean active;
    private boolean hovered;
    private boolean integrated;
    private boolean integrationKnown;
    private float holdProgress;
    private float wakeLevel;
    private float flashLevel;
    private final float[] shiftX;
    private final float[] shiftY;
    private final float[] alpha;
    private final boolean[] interactive;
    private final AiSubsystemLayer layer;

    AiSubsystemView(AiSubsystemOrbit orbit) {
        this(orbit, AiSubsystemNodes.subsystems());
    }

    private AiSubsystemView(AiSubsystemOrbit orbit, List<SkillNode> subsystems) {
        this.orbit = orbit;
        this.integrationNode = orbit.integrationNode();
        this.subsystems = integrationNode == null ? List.of() : subsystems;
        this.ringReach = ringReach(integrationNode, this.subsystems);
        int slots = integrationNode == null ? 0 : this.subsystems.size() + 1;
        shiftX = new float[slots];
        shiftY = new float[slots];
        alpha = new float[slots];
        interactive = new boolean[slots];
        if (integrationNode != null) {
            slotByNode.put(integrationNode, 0);
            for (int index = 0; index < this.subsystems.size(); index++) {
                slotByNode.put(this.subsystems.get(index), index + 1);
            }
        }
        layer = integrationNode == null ? AiSubsystemLayer.NONE
                : new AiSubsystemLayer(integrationNode, slotByNode, shiftX, shiftY, alpha, interactive, INTEGRATION_NODE_SIZE * HIT_SHARE, 1f, true);
    }

    private static float ringReach(SkillNode integrationNode, List<SkillNode> subsystems) {
        float reach = INTEGRATION_NODE_SIZE / 2f;
        if (integrationNode == null) {
            return reach + LAYOUT_MARGIN;
        }
        for (SkillNode subsystem : subsystems) {
            reach = Math.max(reach, (float) Math.hypot(subsystem.getX() - integrationNode.getX(), subsystem.getY() - integrationNode.getY()));
        }
        return reach + LAYOUT_MARGIN;
    }

    boolean isAvailable() {
        return integrationNode != null;
    }

    SkillNode integrationNode() {
        return integrationNode;
    }

    boolean isActive() {
        return active;
    }

    void enter() {
        active = isAvailable();
    }

    void leave() {
        active = false;
    }

    void setHovered(boolean hovered) {
        this.hovered = hovered;
    }

    void setIntegration(boolean nowIntegrated, float integrationHoldProgress) {
        if (!integrationKnown) {
            integrationKnown = true;
            wakeLevel = nowIntegrated ? 1f : 0f;
        } else if (nowIntegrated && !integrated) {
            flashLevel = 1f;
        }
        integrated = nowIntegrated;
        holdProgress = nowIntegrated ? 0f : Easing.unit(integrationHoldProgress);
    }

    boolean isSpiralling() {
        return expansion > SETTLED && expansion < 1f - SETTLED;
    }

    float focusX() {
        return orbit.x();
    }

    float focusY() {
        return orbit.y();
    }

    float fitZoom(PositionAPI canvasPosition) {
        float fitted = Math.min(canvasPosition.getWidth(), canvasPosition.getHeight()) / 2f * FIT_SHARE / ringReach;
        return Math.max(SmoothZoom.MIN_ZOOM, Math.min(SmoothZoom.MAX_ZOOM, fitted));
    }

    void advance(float amount, SkillNode pickedSubsystem) {
        if (!isAvailable()) {
            return;
        }
        orbit.advance(amount);
        animationSeconds = (animationSeconds + amount) % ANIMATION_LOOP_SECONDS;
        wakeLevel = Easing.step(wakeLevel, integrated, amount / WAKE_SECONDS);
        flashLevel = Math.max(0f, flashLevel - amount / FLASH_SECONDS);
        expansion = Easing.step(expansion, active && pickedSubsystem == null, amount / SPIRAL_SECONDS);
        viewLevel = Easing.step(viewLevel, active, amount / VIEW_FADE_SECONDS);
        updateLayer(pickedSubsystem);
    }

    AiSubsystemLayer layer() {
        return layer;
    }

    private void updateLayer(SkillNode pickedSubsystem) {
        float integrationX = focusX();
        float integrationY = focusY();
        float shown = Easing.smooth(expansion);
        float pickedPresence = pickedSubsystem == null ? 0f : 1f - shown;
        shiftX[0] = integrationX - integrationNode.getX();
        shiftY[0] = integrationY - integrationNode.getY();
        alpha[0] = 1f - pickedPresence;
        interactive[0] = !isSpiralling();
        double turn = SPIRAL_TURN_RADIANS * (1f - shown);
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        for (int index = 0; index < subsystems.size(); index++) {
            SkillNode subsystem = subsystems.get(index);
            float offsetX = (subsystem.getX() - integrationNode.getX()) * shown;
            float offsetY = (subsystem.getY() - integrationNode.getY()) * shown;
            int slot = index + 1;
            shiftX[slot] = integrationX + offsetX * cos - offsetY * sin - subsystem.getX();
            shiftY[slot] = integrationY + offsetX * sin + offsetY * cos - subsystem.getY();
            boolean picked = subsystem == pickedSubsystem;
            alpha[slot] = picked ? 1f : shown;
            interactive[slot] = active && (picked ? expansion <= SETTLED : expansion >= 1f - SETTLED);
        }
        layer.setSurroundings(1f - SURROUNDING_DIM * Easing.smooth(viewLevel), !active);
    }

    static float holdFillBottom(float progress) {
        return HUB_FRACTION - progress * (HUB_FRACTION - SPINE_BOTTOM_FRACTION);
    }

    static float holdFillTop(float progress) {
        return HUB_FRACTION + progress * (SPINE_TOP_FRACTION - HUB_FRACTION);
    }

    void render(TreeViewport viewport, float alphaMult) {
        if (!isAvailable() || alphaMult <= 0f) {
            return;
        }
        float screenX = viewport.screenX(focusX());
        float screenY = viewport.screenY(focusY());
        float screenSize = INTEGRATION_NODE_SIZE * viewport.zoom();
        if (!viewport.isVisible(screenX, screenY, screenSize)) {
            return;
        }
        float angleDeg = -(orbit.angleDeg() + 90f);
        if (circuitColour == null) {
            circuitColour = Misc.getStoryOptionColor();
        }
        SpriteDraw.drawAtCenter(spriteCache, SPRITE_PATH, screenX, screenY, screenSize, screenSize, tintFor(wakeLevel), alphaMult, angleDeg);
        SpriteAPI glowTexture = spriteCache.texture(SPRITE_PATH);
        if (glowTexture != null && (holdProgress > 0f || wakeLevel > 0f || flashLevel > 0f || hovered && !active)) {
            try (TexturedQuadBatch quads = glowQuads.beginAdditive(glowTexture)) {
                drawIntegrationGlow(quads, screenX, screenY, screenSize, angleDeg, alphaMult);
            }
        }
        float packetAlpha = Math.max(wakeLevel, holdProgress) * alphaMult;
        SpriteAPI packetTexture = packetAlpha > 0f ? spriteCache.texture(PACKET_PATH) : null;
        if (packetTexture != null) {
            try (TexturedQuadBatch quads = glowQuads.beginAdditive(packetTexture)) {
                drawPackets(quads, screenX, screenY, screenSize, angleDeg, packetAlpha);
            }
        }
    }

    private Color tintFor(float wake) {
        if (Float.compare(wake, shownTintWake) != 0) {
            shownTintWake = wake;
            shownTint = ColorUtil.lighten(DORMANT_TINT, wake);
        }
        return shownTint;
    }

    private void drawIntegrationGlow(TexturedQuadBatch quads, float screenX, float screenY, float screenSize, float angleDeg, float alphaMult) {
        if (hovered && !active) {
            quads.quadAtCenter(screenX, screenY, screenSize, screenSize, angleDeg, HOVER_GLOW, alphaMult * HOVER_GLOW_ALPHA);
        }
        if (holdProgress > 0f) {
            float bottom = holdFillBottom(holdProgress);
            float top = holdFillTop(holdProgress);
            quads.bandAtCenter(bottom, top, screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, alphaMult * HOLD_FILL_ALPHA);
            quads.bandAtCenter(bottom, bottom + FRONT_WIDTH, screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, alphaMult);
            quads.bandAtCenter(top - FRONT_WIDTH, top, screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, alphaMult);
        }
        if (wakeLevel > 0f) {
            float breath = (float) Math.sin(2 * Math.PI * animationSeconds / BREATH_SECONDS);
            quads.quadAtCenter(screenX, screenY, screenSize, screenSize, angleDeg, circuitColour,
                    alphaMult * wakeLevel * (BREATH_BASE_ALPHA + BREATH_SWING_ALPHA * breath));
            float travel = (animationSeconds % PULSE_PERIOD_SECONDS) / PULSE_TRAVEL_SECONDS;
            if (travel < 1f) {
                float reach = Easing.smooth(travel);
                float pulseAlpha = alphaMult * wakeLevel * PULSE_ALPHA * (1f - travel);
                float down = holdFillBottom(reach);
                float up = holdFillTop(reach);
                quads.bandAtCenter(down, down + PULSE_WIDTH, screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, pulseAlpha);
                quads.bandAtCenter(up - PULSE_WIDTH, up, screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, pulseAlpha);
            }
        }
        if (flashLevel > 0f) {
            quads.quadAtCenter(screenX, screenY, screenSize, screenSize, angleDeg, circuitColour, alphaMult * FLASH_ALPHA * flashLevel * flashLevel);
        }
    }

    private void drawPackets(TexturedQuadBatch quads, float screenX, float screenY, float screenSize, float angleDeg, float packetAlpha) {
        double angle = Math.toRadians(angleDeg);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float hubOffsetY = (HUB_FRACTION - 0.5f) * screenSize;
        float halfWidth = DISC_HALF_WIDTH_SHARE * screenSize;
        float halfHeight = DISC_HALF_HEIGHT_SHARE * screenSize;
        float packetSize = PACKET_SIZE_SHARE * screenSize;
        double spin = 2 * Math.PI * animationSeconds / PACKET_SECONDS;
        for (int packet = 0; packet < PACKETS; packet++) {
            double phase = spin + packet * 2 * Math.PI / PACKETS;
            float depth = (float) Math.sin(phase);
            float localX = halfWidth * (float) Math.cos(phase);
            float localY = hubOffsetY + halfHeight * depth;
            float packetX = screenX + localX * cos - localY * sin;
            float packetY = screenY + localX * sin + localY * cos;
            float nearness = 0.55f - 0.45f * depth;
            quads.quadAtCenter(packetX, packetY, packetSize, packetSize, 0f, circuitColour, packetAlpha * nearness);
        }
    }
}
