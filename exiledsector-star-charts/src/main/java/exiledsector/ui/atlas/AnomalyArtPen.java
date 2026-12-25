package exiledsector.ui.atlas;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.util.SpriteDraw;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

final class AnomalyArtPen {

    private final SpriteCache spriteCache = new SpriteCache(AtlasSystemArt.class);
    private float pieceX;
    private float pieceY;
    private float piecePlaneX;
    private float piecePlaneY;
    private float pieceScale = 1f;

    SpriteCache spriteCache() {
        return spriteCache;
    }

    float screenX() {
        return pieceX;
    }

    float screenY() {
        return pieceY;
    }

    float planeX() {
        return piecePlaneX;
    }

    float planeY() {
        return piecePlaneY;
    }

    float scale() {
        return pieceScale;
    }

    static float orbitAngle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, float degreesPerSecond) {
        return frame.stillOrbits ? piece.angle() : travelAngle(piece, frame, degreesPerSecond);
    }

    static float travelAngle(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, float degreesPerSecond) {
        return piece.angle() + frame.elapsedSeconds * degreesPerSecond;
    }

    static boolean onPlanet(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        return piece.planet() >= 0 && piece.planet() < frame.planetX.length;
    }

    void queueAtOrbit(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        aroundCentre(piece, frame, piece.speed());
        AtlasSystemArt.queue(order, frame, index, 0, piecePlaneY);
    }

    void aroundCentre(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, float degreesPerSecond) {
        aroundCentre(orbitAngle(piece, frame, degreesPerSecond), piece.orbit() * frame.reach, frame);
    }

    void aroundCentre(float angleDegrees, float distance, AtlasSystemArt.Frame frame) {
        double angle = Math.toRadians(angleDegrees);
        onPlane((float) Math.cos(angle) * distance, (float) Math.sin(angle) * distance, frame);
    }

    void onPlane(float planeX, float planeY, AtlasSystemArt.Frame frame) {
        piecePlaneX = planeX;
        piecePlaneY = planeY;
        pieceX = frame.camera.screenX(planeX, planeY);
        pieceY = frame.camera.screenY(planeY);
        pieceScale = frame.camera.sizeAt(planeY);
    }

    float orbitHeading(float orbitAngleDegrees, AtlasSystemArt.Frame frame) {
        return frame.camera.screenHeading(piecePlaneX, piecePlaneY, orbitAngleDegrees + 90f);
    }

    static void planeVertex(AtlasSystemArt.Frame frame, float planeX, float planeY) {
        GL11.glVertex2f(frame.camera.screenX(planeX, planeY), frame.camera.screenY(planeY));
    }

    static void drawCell(SpriteAPI sheet, int cell, float x, float y, float size, float angle, Color tint, float alpha, boolean additive) {
        SpriteDraw.drawCellAtCenter(sheet, AtlasSystemArt.SHEET_SIDE, AtlasSystemArt.SHEET_SIDE, cell, x, y, size, size, angle, tint, alpha, additive);
    }

    void drawSprite(String path, float x, float y, float height, float aspect, float facingDegrees, Color tint, float alpha) {
        SpriteDraw.drawAtCenter(spriteCache, path, x, y, height * aspect, height, tint, alpha, facingDegrees - 90f);
    }

    void drawGlow(float x, float y, float size, Color colour, float alpha) {
        SpriteDraw.drawAdditiveAtCenter(spriteCache, AtlasSystemArt.GLOW, x, y, size, size, colour, alpha);
    }
}
