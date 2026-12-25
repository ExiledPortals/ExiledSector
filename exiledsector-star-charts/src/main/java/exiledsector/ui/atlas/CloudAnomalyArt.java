package exiledsector.ui.atlas;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.Easing;
import exiledsector.ui.util.SpriteDraw;

import java.awt.Color;

final class CloudAnomalyArt implements AtlasSystemArt.AnomalyArt {

    private static final String CLOUD_SHEET = "graphics/fx/cleaner_clouds00.png";
    private static final float NEBULA_ALPHA = 0.6f;
    private static final float NEBULA_ORBIT_DEGREES_PER_SECOND = 1f;
    private static final float STORM_ARC_DEGREES = 80f;
    private static final int STORM_PUFFS = 7;
    private static final float STORM_FLASH_SECONDS = 1.3f;

    private final AnomalyArtPen pen;

    CloudAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    void renderNebula(AtlasSystemArt.Layout layout, AtlasSystemArt.Frame frame) {
        if (layout.nebulaSheet() == null) {
            return;
        }
        SpriteAPI sheet = pen.spriteCache().sprite(layout.nebulaSheet());
        if (sheet == null) {
            return;
        }
        for (AtlasSystemArt.Piece piece : layout.pieces()) {
            if (piece.kind() == AtlasSystemArt.Kind.NEBULA_PUFF) {
                pen.aroundCentre(piece, frame, NEBULA_ORBIT_DEGREES_PER_SECOND);
                float size = piece.size() * frame.radius * 2f * pen.scale();
                AnomalyArtPen.drawCell(sheet, piece.variant(), pen.screenX(), pen.screenY(), size, piece.angle() + frame.elapsedSeconds * piece.speed(),
                        Color.WHITE, NEBULA_ALPHA * frame.alpha, false);
            }
        }
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        if (piece.kind() == AtlasSystemArt.Kind.STORM) {
            for (int puff = 0; puff < STORM_PUFFS; puff++) {
                placeStormPuff(piece, frame, puff);
                AtlasSystemArt.queue(order, frame, index, puff, pen.planeY());
            }
        }
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        if (piece.kind() == AtlasSystemArt.Kind.STORM) {
            drawStormPuff(piece, frame, part);
        }
    }

    private float placeStormPuff(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int puff) {
        float size = piece.size() * frame.radius * 2f;
        float across = puff / (float) (STORM_PUFFS - 1) * 2f - 1f;
        float wobble = (float) Math.sin(puff * 1.7f + frame.elapsedSeconds * 0.5f) * size * 0.15f;
        pen.aroundCentre(AnomalyArtPen.travelAngle(piece, frame, piece.speed()) + across * STORM_ARC_DEGREES / 2f, piece.orbit() * frame.reach + wobble, frame);
        return across;
    }

    private void drawStormPuff(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame, int puff) {
        SpriteAPI clouds = pen.spriteCache().sprite(CLOUD_SHEET);
        if (clouds == null) {
            return;
        }
        int flashing = Math.floorMod((int) Math.floor(frame.elapsedSeconds / STORM_FLASH_SECONDS) * 3 + piece.variant(), STORM_PUFFS);
        float flash = 1f - Easing.cycle(frame.elapsedSeconds / STORM_FLASH_SECONDS, 1f);
        float across = placeStormPuff(piece, frame, puff);
        float size = piece.size() * frame.radius * 2f * pen.scale();
        float edgeFade = 1f - across * across * 0.6f;
        SpriteDraw.drawCellAtCenter(clouds, AtlasSystemArt.CLOUD_SHEET_SIDE, AtlasSystemArt.CLOUD_SHEET_SIDE, puff + piece.variant(), pen.screenX(),
                pen.screenY(), size, size, puff * 47f + frame.elapsedSeconds * 4f, AtlasSystemArt.STORM_TINT, 0.45f * edgeFade * frame.alpha, false);
        if (puff == flashing) {
            pen.drawGlow(pen.screenX(), pen.screenY(), size * 0.8f, AtlasSystemArt.LIGHTNING_COLOUR, flash * edgeFade * frame.alpha);
        }
    }
}
