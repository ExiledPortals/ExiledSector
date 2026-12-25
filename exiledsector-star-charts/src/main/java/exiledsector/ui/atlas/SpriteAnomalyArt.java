package exiledsector.ui.atlas;

import com.fs.starfarer.api.util.Misc;
import exiledsector.Easing;
import exiledsector.ui.util.GlScope;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

final class SpriteAnomalyArt implements AtlasSystemArt.AnomalyArt {

    private static final String RESEARCH_STATION_SPRITE = "graphics/stations/station_side00.png";
    private static final String FORGE_SPRITE = "graphics/stations/station_mining00.png";
    private static final String POST_SPRITE = "graphics/stations/station_side07.png";
    private static final String CONVOY_SPRITE = "graphics/ships/buffalo/buffalo_base.png";
    private static final String ATTACKER_SPRITE = "graphics/ships/lasher/lasher_base.png";
    private static final String DEFENDER_SPRITE = "graphics/ships/wolf/wolf_base.png";
    private static final float CONVOY_ASPECT = 100f / 150f;
    private static final float ATTACKER_ASPECT = 68f / 96f;
    private static final float DEFENDER_ASPECT = 52f / 96f;
    private static final int CONVOY_SHIPS = 3;
    private static final float CONVOY_SPACING_DEGREES = 7f;
    private static final float BATTLE_SHOT_SECONDS = 0.45f;
    private static final int BATTLE_SHIPS = 3;
    private static final float RADAR_DEGREES_PER_SECOND = 90f;
    private static final float RADAR_WIDTH_DEGREES = 35f;
    private static final Color FORGE_GLOW = new Color(255, 140, 40);
    private static final Color RADAR_COLOUR = new Color(120, 255, 140);
    private static final Color SHOT_COLOUR = new Color(255, 210, 120);

    private final AnomalyArtPen pen;

    SpriteAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        if (piece.kind() == AtlasSystemArt.Kind.CONVOY) {
            for (int ship = 0; ship < CONVOY_SHIPS; ship++) {
                pen.aroundCentre(convoyShipAngle(piece, frame, ship), piece.orbit() * frame.reach, frame);
                AtlasSystemArt.queue(order, frame, index, ship, pen.planeY());
            }
        } else {
            pen.queueAtOrbit(piece, index, frame, order);
        }
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        switch (piece.kind()) {
            case RESEARCH_STATION -> drawOrbitingSprite(piece, frame, RESEARCH_STATION_SPRITE, 1f, null);
            case BATTLE -> drawBattle(piece, frame);
            case CONVOY -> drawConvoyShip(piece, frame, part);
            case FORGE -> drawOrbitingSprite(piece, frame, FORGE_SPRITE, 1f, FORGE_GLOW);
            case LISTENING_POST -> drawListeningPost(piece, frame);
            default -> {
            }
        }
    }

    private void drawOrbitingSprite(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, String path, float aspect, Color glow) {
        float orbitAngle = AnomalyArtPen.orbitAngle(piece, frame, piece.speed());
        pen.aroundCentre(orbitAngle, piece.orbit() * frame.reach, frame);
        float size = piece.size() * frame.radius * pen.scale();
        if (glow != null) {
            float pulse = (float) Math.sin(frame.elapsedSeconds * 2f) * 0.25f + 0.75f;
            pen.drawGlow(pen.screenX(), pen.screenY(), size * 2.4f, glow, 0.6f * pulse * frame.alpha);
        }
        pen.drawSprite(path, pen.screenX(), pen.screenY(), size, aspect, pen.orbitHeading(orbitAngle, frame), Color.WHITE, frame.alpha);
    }

    private void drawBattle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        float orbitAngle = AnomalyArtPen.orbitAngle(piece, frame, piece.speed());
        pen.aroundCentre(orbitAngle, piece.orbit() * frame.reach, frame);
        float size = piece.size() * frame.radius;
        double axis = Math.toRadians(orbitAngle + 90f);
        float axisX = (float) Math.cos(axis);
        float axisY = (float) Math.sin(axis);
        float centreX = pen.planeX();
        float centreY = pen.planeY();
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1f : 1f;
            for (int ship = 0; ship < BATTLE_SHIPS; ship++) {
                float bob = (float) Math.sin(frame.elapsedSeconds * 1.3f + ship + side * 2f) * size * 0.15f;
                float spread = (ship - 1) * size * 1.3f;
                pen.onPlane(centreX + axisX * sign * size * 2.5f - axisY * spread + axisX * bob,
                        centreY + axisY * sign * size * 2.5f + axisX * spread + axisY * bob, frame);
                float heading = pen.orbitHeading(orbitAngle, frame);
                pen.drawSprite(side == 0 ? ATTACKER_SPRITE : DEFENDER_SPRITE, pen.screenX(), pen.screenY(), size * pen.scale(),
                        side == 0 ? ATTACKER_ASPECT : DEFENDER_ASPECT, side == 0 ? heading : heading + 180f, Color.WHITE, frame.alpha);
            }
        }
        float shotCycle = frame.elapsedSeconds / BATTLE_SHOT_SECONDS;
        int shot = (int) Math.floor(shotCycle) + piece.variant();
        float fade = 1f - Easing.cycle(shotCycle, 1f);
        int from = Math.floorMod(shot * 7, BATTLE_SHIPS);
        int to = Math.floorMod(shot * 11 + 1, BATTLE_SHIPS);
        float firing = shot % 2 == 0 ? -1f : 1f;
        pen.onPlane(centreX + axisX * firing * size * 2.5f - axisY * (from - 1) * size * 1.3f,
                centreY + axisY * firing * size * 2.5f + axisX * (from - 1) * size * 1.3f, frame);
        float fromX = pen.screenX();
        float fromY = pen.screenY();
        pen.onPlane(centreX - axisX * firing * size * 2.5f - axisY * (to - 1) * size * 1.3f,
                centreY - axisY * firing * size * 2.5f + axisX * (to - 1) * size * 1.3f, frame);
        try (GlScope shotScope = GlScope.flat().additive().lineWidth(1.5f)) {
            GL11.glBegin(GL11.GL_LINES);
            Misc.setColor(SHOT_COLOUR, fade * frame.alpha);
            GL11.glVertex2f(fromX, fromY);
            GL11.glVertex2f(pen.screenX(), pen.screenY());
            GL11.glEnd();
        }
        pen.drawGlow(pen.screenX(), pen.screenY(), size * 1.4f * pen.scale(), SHOT_COLOUR, fade * 0.8f * frame.alpha);
    }

    private static float convoyShipAngle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int ship) {
        return AnomalyArtPen.travelAngle(piece, frame, piece.speed()) - ship * CONVOY_SPACING_DEGREES;
    }

    private void drawConvoyShip(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int ship) {
        float shipAngle = convoyShipAngle(piece, frame, ship);
        pen.aroundCentre(shipAngle, piece.orbit() * frame.reach, frame);
        pen.drawSprite(CONVOY_SPRITE, pen.screenX(), pen.screenY(), piece.size() * frame.radius * pen.scale(), CONVOY_ASPECT,
                pen.orbitHeading(shipAngle, frame), Color.WHITE, frame.alpha);
    }

    private void drawListeningPost(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        drawOrbitingSprite(piece, frame, POST_SPRITE, 1f, null);
        float sweepRadius = piece.size() * frame.radius * 2.2f;
        float sweep = frame.elapsedSeconds * RADAR_DEGREES_PER_SECOND;
        int steps = 8;
        try (GlScope radar = GlScope.flat().additive()) {
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            Misc.setColor(RADAR_COLOUR, 0.35f * frame.alpha);
            AnomalyArtPen.planeVertex(frame, pen.planeX(), pen.planeY());
            for (int step = 0; step <= steps; step++) {
                float share = step / (float) steps;
                double angle = Math.toRadians(sweep - RADAR_WIDTH_DEGREES * share);
                Misc.setColor(RADAR_COLOUR, 0.3f * (1f - share) * frame.alpha);
                AnomalyArtPen.planeVertex(frame, pen.planeX() + (float) Math.cos(angle) * sweepRadius, pen.planeY() + (float) Math.sin(angle) * sweepRadius);
            }
            GL11.glEnd();
        }
    }
}
