package exiledsector.ui.decoration;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.Easing;
import exiledsector.skills.skilleffect.render.FallbackSupport;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.util.TexturedQuadBatch;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.Random;

public final class GhostFlight {

    public static final String TEXTURE_PATH = "graphics/icons/fleet_triangle.png";
    private static final int GHOSTS_PER_FLIGHT = 3;
    private static final float MIN_FLIGHT_SECONDS = 2.5f;
    private static final float FADE_SECONDS = 0.6f;
    private static final float MAX_ARC_RATIO = 0.2f;
    private static final float WING_BACK_SPACING = 0.9f;
    private static final float WING_SIDE_SPACING = 0.75f;
    private static final float WOBBLE_RATIO = 0.15f;
    private static final float WOBBLE_FREQUENCY = 3f;
    private static final float FLICKER_FREQUENCY = 5f;
    private static final float MIN_ALPHA = 0.45f;
    private static final float MAX_ALPHA = 0.9f;
    private static final Color FALLBACK_COLOR = new Color(155, 155, 155);

    private static Color neutralFactionColor;

    private final float startX;
    private final float startY;
    private final float controlX;
    private final float controlY;
    private final float endX;
    private final float endY;
    private final float flightDuration;
    private final float animationPhase;
    private float flightElapsed;

    private GhostFlight(float fromX, float fromY, float toX, float toY, float flightDuration, float arcOffset, float animationPhase) {
        startX = fromX;
        startY = fromY;
        endX = toX;
        endY = toY;
        float deltaX = toX - fromX;
        float deltaY = toY - fromY;
        float length = (float) Math.sqrt(deltaX * deltaX + deltaY * deltaY);
        float midX = (fromX + toX) / 2f;
        float midY = (fromY + toY) / 2f;
        controlX = length <= 0f ? midX : midX - deltaY / length * arcOffset;
        controlY = length <= 0f ? midY : midY + deltaX / length * arcOffset;
        this.flightDuration = flightDuration;
        this.animationPhase = animationPhase;
    }

    public static Color color() {
        if (neutralFactionColor == null) {
            neutralFactionColor = FallbackSupport.getOrFallback(
                    () -> Global.getSector().getFaction(Factions.NEUTRAL).getBaseUIColor(), FALLBACK_COLOR,
                    Logger.getLogger(GhostFlight.class), "Failed to read neutral faction colour");
        }
        return neutralFactionColor;
    }

    public static GhostFlight between(float fromX, float fromY, float toX, float toY, float speed, Random random) {
        float distance = (float) Math.hypot(toX - fromX, toY - fromY);
        return new GhostFlight(fromX, fromY, toX, toY, Math.max(MIN_FLIGHT_SECONDS, distance / speed),
                (random.nextFloat() * 2f - 1f) * MAX_ARC_RATIO * distance, random.nextFloat() * 10f);
    }

    public boolean advance(float amount) {
        flightElapsed += amount;
        return flightElapsed >= flightDuration;
    }

    public void draw(TexturedQuadBatch quads, Color ghostColor, float ghostSize, TreeViewport viewport, float alphaMult) {
        float t = flightElapsed / flightDuration;
        float u = 1f - t;
        float leaderX = u * u * startX + 2f * u * t * controlX + t * t * endX;
        float leaderY = u * u * startY + 2f * u * t * controlY + t * t * endY;
        float headingX = 2f * u * (controlX - startX) + 2f * t * (endX - controlX);
        float headingY = 2f * u * (controlY - startY) + 2f * t * (endY - controlY);
        float headingLength = (float) Math.sqrt(headingX * headingX + headingY * headingY);
        if (headingLength <= 0f) {
            headingX = 1f;
            headingY = 0f;
        } else {
            headingX /= headingLength;
            headingY /= headingLength;
        }
        float fade = Math.min(1f, Math.min(flightElapsed, flightDuration - flightElapsed) / FADE_SECONDS);
        float screenAngle = (float) Math.toDegrees(Math.atan2(-headingY, headingX));
        float spacing = ghostSize / viewport.zoom();

        for (int i = 0; i < GHOSTS_PER_FLIGHT; i++) {
            float back = i == 0 ? 0f : -WING_BACK_SPACING * spacing;
            float side = sideOffset(i, spacing);
            float flicker = (float) (0.5 + 0.5 * Math.sin(FLICKER_FREQUENCY * flightElapsed + animationPhase + i * 2.1));
            float ghostAlpha = Easing.lerp(MIN_ALPHA, MAX_ALPHA, flicker) * fade * alphaMult;
            quads.quadAtCenter(viewport.screenX(leaderX + headingX * back - headingY * side),
                    viewport.screenY(leaderY + headingY * back + headingX * side),
                    ghostSize, ghostSize, screenAngle - 90f, ghostColor, ghostAlpha);
        }
    }

    private float sideOffset(int index, float spacing) {
        float side = 0f;
        if (index > 0) {
            side = (index == 1 ? 1f : -1f) * WING_SIDE_SPACING * spacing;
        }
        return side + (float) Math.sin(WOBBLE_FREQUENCY * flightElapsed + animationPhase + index) * WOBBLE_RATIO * spacing;
    }
}
