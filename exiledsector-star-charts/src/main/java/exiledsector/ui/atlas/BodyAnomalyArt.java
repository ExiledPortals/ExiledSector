package exiledsector.ui.atlas;

import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.Easing;
import exiledsector.ui.belt.AuroraBeltRenderer;
import exiledsector.ui.belt.BandArc;
import exiledsector.ui.belt.RadialBand;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.UnitCircle;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class BodyAnomalyArt implements AtlasSystemArt.AnomalyArt {

    private static final float FLARE_SECONDS = 2.4f;
    private static final float AURORA_INNER_SHARE = 1.1f;
    private static final float AURORA_OUTER_SHARE = 1.7f;
    private static final float SCAN_SECONDS = 2.5f;
    private static final float PULSAR_WIDTH_DEGREES = 4f;
    private static final Color ACCRETION_COLOUR = new Color(255, 150, 60);
    private static final Color PULSAR_COLOUR = new Color(170, 210, 255);
    private static final Color SCAN_COLOUR = new Color(255, 190, 90);
    private static final float ACCRETION_INNER_SHARE = 1.25f;
    private static final float ACCRETION_OUTER_SHARE = 2.4f;
    private static final float SCAN_START_SHARE = 1.1f;
    private static final float SCAN_GROWTH_SHARE = 1.3f;
    private static final UnitCircle RING_CIRCLE = UnitCircle.of(40);

    private final AnomalyArtPen pen;
    private final Vector2f bandCentre = new Vector2f();

    BodyAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        switch (piece.kind()) {
            case ACCRETION -> AtlasSystemArt.queueAround(order, frame, index, frame.starPlaneY,
                    frame.starPlanePixels * (ACCRETION_INNER_SHARE + ACCRETION_OUTER_SHARE) / 2f);
            case PULSAR -> {
                for (int side = 0; side < 2; side++) {
                    double beam = Math.toRadians(pulsarSweep(piece, frame) + side * 180f);
                    AtlasSystemArt.queue(order, frame, index, side, frame.starPlaneY + (float) Math.sin(beam) * pulsarLength(piece, frame) / 2f);
                }
            }
            case AURORA -> AtlasSystemArt.queueAround(order, frame, index,
                    AnomalyArtPen.onPlanet(piece, frame) ? frame.planetPlaneY[piece.planet()] : frame.starPlaneY,
                    auroraBodyPlanePixels(piece, frame) * (AURORA_INNER_SHARE + AURORA_OUTER_SHARE) / 2f);
            case FLARE -> AtlasSystemArt.queue(order, frame, index, 0, frame.starPlaneY + (float) Math.sin(flareAngle(piece, frame)) * frame.starPlanePixels);
            case EXCAVATION -> {
                if (AnomalyArtPen.onPlanet(piece, frame)) {
                    AtlasSystemArt.queueAround(order, frame, index, frame.planetPlaneY[piece.planet()],
                            frame.planetPlanePixels[piece.planet()] * (SCAN_START_SHARE + SCAN_GROWTH_SHARE / 2f));
                }
            }
            default -> {
            }
        }
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        switch (piece.kind()) {
            case ACCRETION -> drawAccretion(frame, AtlasSystemArt.arcs(frame)[part]);
            case PULSAR -> drawPulsarBeam(piece, frame, part);
            case AURORA -> drawAurora(piece, frame, AtlasSystemArt.arcs(frame)[part]);
            case FLARE -> drawFlare(piece, frame);
            case EXCAVATION -> drawExcavation(piece, frame, part);
            default -> {
            }
        }
    }

    private void drawAccretion(AtlasSystemArt.Frame frame, BandArc arc) {
        SpriteAPI texture = pen.spriteCache().texture(AtlasSystemArt.AURORA_TEXTURE);
        if (texture == null) {
            return;
        }
        bandCentre.set(frame.starPlaneX, frame.starPlaneY);
        AuroraBeltRenderer.renderArcOnPlane(texture, new RadialBand(bandCentre, frame.starPlanePixels * ACCRETION_INNER_SHARE,
                frame.starPlanePixels * ACCRETION_OUTER_SHARE), ACCRETION_COLOUR, 0.8f * frame.alpha, frame.elapsedSeconds * 3f, 1f, arc, frame.camera);
    }

    private static float pulsarSweep(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return piece.angle() + frame.elapsedSeconds * piece.speed();
    }

    private static float pulsarLength(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return piece.orbit() * frame.reach;
    }

    private static void drawPulsarBeam(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int side) {
        double centre = Math.toRadians(pulsarSweep(piece, frame) + side * 180f);
        double half = Math.toRadians(PULSAR_WIDTH_DEGREES);
        float length = pulsarLength(piece, frame);
        try (GlScope beam = GlScope.flat().additive()) {
            GL11.glBegin(GL11.GL_TRIANGLES);
            Misc.setColor(PULSAR_COLOUR, 0.55f * frame.alpha);
            AnomalyArtPen.planeVertex(frame, frame.starPlaneX, frame.starPlaneY);
            Misc.setColor(PULSAR_COLOUR, 0f);
            AnomalyArtPen.planeVertex(frame, frame.starPlaneX + (float) Math.cos(centre - half) * length,
                    frame.starPlaneY + (float) Math.sin(centre - half) * length);
            AnomalyArtPen.planeVertex(frame, frame.starPlaneX + (float) Math.cos(centre + half) * length,
                    frame.starPlaneY + (float) Math.sin(centre + half) * length);
            GL11.glEnd();
        }
    }

    private static float auroraBodyPlanePixels(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return AnomalyArtPen.onPlanet(piece, frame) ? frame.planetPlanePixels[piece.planet()] : frame.starPlanePixels;
    }

    private void drawAurora(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, BandArc arc) {
        SpriteAPI texture = pen.spriteCache().texture(AtlasSystemArt.AURORA_TEXTURE);
        if (texture == null) {
            return;
        }
        boolean onPlanet = AnomalyArtPen.onPlanet(piece, frame);
        float bodyPlanePixels = auroraBodyPlanePixels(piece, frame);
        float shift = Easing.pulse(frame.elapsedSeconds * 0.7f + piece.variant());
        bandCentre.set(onPlanet ? frame.planetPlaneX[piece.planet()] : frame.starPlaneX, onPlanet ? frame.planetPlaneY[piece.planet()] : frame.starPlaneY);
        AuroraBeltRenderer.renderArcOnPlane(texture, new RadialBand(bandCentre, bodyPlanePixels * AURORA_INNER_SHARE, bodyPlanePixels * AURORA_OUTER_SHARE),
                Misc.interpolateColor(AtlasSystemArt.AURORA_COLOUR, AtlasSystemArt.AURORA_SHIFT_COLOUR, shift), 0.75f * frame.alpha, frame.elapsedSeconds, 1f, arc,
                frame.camera);
    }

    private static float flareCycle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return frame.elapsedSeconds / FLARE_SECONDS + piece.variant() / (float) AtlasSystemArt.FLARES;
    }

    private static double flareAngle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return Math.toRadians(piece.angle() + Math.floor(flareCycle(piece, frame)) * FlareWeather.GOLDEN_ANGLE_DEGREES);
    }

    private void drawFlare(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        float progress = Easing.cycle(flareCycle(piece, frame), 1f);
        StarFlareGlow.drawRising(pen.spriteCache(), frame.starX, frame.starY, frame.starPixels, flareAngle(piece, frame), frame.camera.flattening(), progress,
                StarFlareGlow.MAP_RISE, frame.starColour, frame.alpha);
    }

    private void drawExcavation(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int part) {
        if (!AnomalyArtPen.onPlanet(piece, frame)) {
            return;
        }
        int planet = piece.planet();
        BandArc[] arcs = AtlasSystemArt.arcs(frame);
        float progress = Easing.cycle(frame.elapsedSeconds / SCAN_SECONDS + piece.variant() * 0.5f, 1f);
        float ringRadius = frame.planetPlanePixels[planet] * (SCAN_START_SHARE + SCAN_GROWTH_SHARE * progress);
        try (GlScope scan = GlScope.flat().additive()) {
            drawScanArc(frame, frame.planetPlaneX[planet], frame.planetPlaneY[planet], ringRadius, arcs[part], (1f - progress) * 0.7f * frame.alpha);
        }
        if (part == arcs.length - 1) {
            float planetPixels = frame.planetPixels[planet];
            double siteAngle = Math.toRadians(piece.angle());
            float glint = (float) Math.sin(frame.elapsedSeconds * 4f + piece.variant()) * 0.3f + 0.7f;
            pen.drawGlow(frame.planetX[planet] + (float) Math.cos(siteAngle) * planetPixels * 0.8f,
                    frame.planetY[planet] + (float) Math.sin(siteAngle) * planetPixels * 0.8f, Math.max(6f, planetPixels * 0.7f), SCAN_COLOUR,
                    glint * frame.alpha);
        }
    }

    private static void drawScanArc(AtlasSystemArt.Frame frame, float planeX, float planeY, float radius, BandArc arc, float alpha) {
        int segments = RING_CIRCLE.segments();
        int first = arc.index() * segments / arc.count();
        int last = (arc.index() + 1) * segments / arc.count();
        GL11.glLineWidth(1.5f);
        Misc.setColor(SCAN_COLOUR, alpha);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int step = first; step <= last; step++) {
            int point = step % segments;
            AnomalyArtPen.planeVertex(frame, planeX + RING_CIRCLE.cos(point) * radius, planeY + RING_CIRCLE.sin(point) * radius);
        }
        GL11.glEnd();
        GL11.glLineWidth(1f);
    }
}
