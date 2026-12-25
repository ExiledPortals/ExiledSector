package exiledsector.ui.atlas;

import com.fs.starfarer.api.graphics.SpriteAPI;

import java.awt.Color;

final class DebrisAnomalyArt implements AtlasSystemArt.AnomalyArt {

    private static final String DEBRIS_SHEET = "graphics/debris/debris_sheet0.png";
    private static final String DEBRIS_GLOW_SHEET = "graphics/debris/debris_sheet0_glow.png";
    private static final int DEBRIS_PIECES = 5;
    private static final Color WRECK_TINT = new Color(170, 165, 160);

    private final AnomalyArtPen pen;

    DebrisAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        pen.queueAtOrbit(piece, index, frame, order);
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        if (piece.kind() == AtlasSystemArt.Kind.WRECK) {
            drawWreck(piece, frame);
        } else {
            drawDebris(piece, frame);
        }
    }

    private void drawWreck(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        SpriteAPI sheet = pen.spriteCache().sprite(DEBRIS_SHEET);
        if (sheet != null) {
            pen.aroundCentre(piece, frame, piece.speed());
            AnomalyArtPen.drawCell(sheet, piece.variant(), pen.screenX(), pen.screenY(), piece.size() * frame.radius * pen.scale(),
                    frame.elapsedSeconds * 20f + piece.angle(), WRECK_TINT, frame.alpha, false);
        }
    }

    private void drawDebris(AtlasSystemArt.Piece piece, AtlasSystemArt.Frame frame) {
        SpriteAPI sheet = pen.spriteCache().sprite(DEBRIS_SHEET);
        SpriteAPI glowSheet = pen.spriteCache().sprite(DEBRIS_GLOW_SHEET);
        if (sheet == null) {
            return;
        }
        pen.aroundCentre(piece, frame, piece.speed());
        float size = piece.size() * frame.radius;
        float centreX = pen.planeX();
        float centreY = pen.planeY();
        for (int index = 0; index < DEBRIS_PIECES; index++) {
            double angle = Math.toRadians(piece.variant() * 37f + index * 72f + frame.elapsedSeconds * piece.speed());
            float distance = size * (0.6f + (index % 3) * 0.55f);
            pen.onPlane(centreX + (float) Math.cos(angle) * distance, centreY + (float) Math.sin(angle) * distance, frame);
            int cell = (piece.variant() + index * 5) % AtlasSystemArt.SHEET_CELLS;
            float spin = (index % 2 == 0 ? 1f : -1f) * frame.elapsedSeconds * piece.speed() * 4f + index * 50f;
            AnomalyArtPen.drawCell(sheet, cell, pen.screenX(), pen.screenY(), size * pen.scale(), spin, Color.WHITE, frame.alpha, false);
            if (glowSheet != null) {
                float flicker = (float) Math.sin(frame.elapsedSeconds * 3f + index) * 0.3f + 0.5f;
                AnomalyArtPen.drawCell(glowSheet, cell, pen.screenX(), pen.screenY(), size * pen.scale(), spin, Color.WHITE, flicker * frame.alpha, true);
            }
        }
    }
}
