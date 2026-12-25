package exiledsector.ui.atlas;

import com.fs.starfarer.api.util.Misc;
import exiledsector.ui.util.GlScope;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.List;

final class RelayAnomalyArt implements AtlasSystemArt.AnomalyArt {

    static final List<String> RELAY_SPRITES = List.of("graphics/ships/nav_buoy.png", "graphics/ships/com_relay.png", "graphics/ships/sensor_array.png");
    static final int RELAY_SPRITE_PART = 0;
    static final int RELAY_LINK_PART = 1;
    private static final List<Float> RELAY_ASPECTS = List.of(1f, 177f / 96f, 1f);
    private static final float RELAY_DASH_LENGTH = 8f;
    private static final Color RELAY_LINK_COLOUR = new Color(110, 200, 255);

    private final AnomalyArtPen pen;
    private final float[] relayPlaneX = new float[RELAY_SPRITES.size()];
    private final float[] relayPlaneY = new float[RELAY_SPRITES.size()];
    private final int[] relayPieces = new int[RELAY_SPRITES.size()];
    private int relayCount;

    RelayAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    void startFrame() {
        relayCount = 0;
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        pen.aroundCentre(piece, frame, piece.speed());
        if (relayCount < relayPlaneX.length) {
            relayPlaneX[relayCount] = pen.planeX();
            relayPlaneY[relayCount] = pen.planeY();
            relayPieces[relayCount] = index;
            relayCount++;
        }
        AtlasSystemArt.queue(order, frame, index, RELAY_SPRITE_PART, pen.planeY());
    }

    void queueLinks(AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        if (relayCount < 2) {
            return;
        }
        int links = relayCount == 2 ? 1 : relayCount;
        for (int link = 0; link < links; link++) {
            int next = (link + 1) % relayCount;
            AtlasSystemArt.queue(order, frame, relayPieces[link], RELAY_LINK_PART + link, (relayPlaneY[link] + relayPlaneY[next]) / 2f);
        }
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        if (part == RELAY_SPRITE_PART) {
            pen.aroundCentre(piece, frame, piece.speed());
            pen.drawSprite(RELAY_SPRITES.get(piece.variant()), pen.screenX(), pen.screenY(), piece.size() * frame.radius * pen.scale(),
                    RELAY_ASPECTS.get(piece.variant()), piece.angle() + frame.elapsedSeconds * 15f, Color.WHITE, frame.alpha);
        } else {
            drawLink(frame, part - RELAY_LINK_PART);
        }
    }

    private void drawLink(AtlasSystemArt.Frame frame, int link) {
        if (link < 0 || link >= relayCount) {
            return;
        }
        int next = (link + 1) % relayCount;
        float pulse = (float) Math.sin(frame.elapsedSeconds * 2.5f) * 0.15f + 0.3f;
        try (GlScope links = GlScope.flat().additive().lineWidth(1f)) {
            GL11.glBegin(GL11.GL_LINES);
            Misc.setColor(RELAY_LINK_COLOUR, pulse * frame.alpha);
            drawDashes(frame, relayPlaneX[link], relayPlaneY[link], relayPlaneX[next], relayPlaneY[next]);
            GL11.glEnd();
        }
    }

    private static void drawDashes(AtlasSystemArt.Frame frame, float fromX, float fromY, float toX, float toY) {
        float deltaX = toX - fromX;
        float deltaY = toY - fromY;
        float length = (float) Math.hypot(deltaX, deltaY);
        if (length <= 0f) {
            return;
        }
        float stepX = deltaX / length;
        float stepY = deltaY / length;
        for (float start = 0f; start < length; start += RELAY_DASH_LENGTH * 2f) {
            float end = Math.min(start + RELAY_DASH_LENGTH, length);
            AnomalyArtPen.planeVertex(frame, fromX + stepX * start, fromY + stepY * start);
            AnomalyArtPen.planeVertex(frame, fromX + stepX * end, fromY + stepY * end);
        }
    }
}
