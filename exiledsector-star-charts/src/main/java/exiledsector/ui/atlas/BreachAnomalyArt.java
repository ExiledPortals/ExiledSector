package exiledsector.ui.atlas;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.charts.anomaly.breach.BreachCorePlugin;
import org.lwjgl.util.vector.Vector2f;

final class BreachAnomalyArt implements AtlasSystemArt.AnomalyArt {

    private final AnomalyArtPen pen;
    private final Vector2f breachCentre = new Vector2f();
    private SpriteAPI breachRing;

    BreachAnomalyArt(AnomalyArtPen pen) {
        this.pen = pen;
    }

    @Override
    public void queue(AtlasSystemArt.Piece piece, int index, AtlasSystemArt.Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        pen.queueAtOrbit(piece, index, frame, order);
    }

    @Override
    public void render(AtlasSystemArt.Piece piece, int part, AtlasSystemArt.Frame frame) {
        SpriteAPI halo = pen.spriteCache().sprite(BreachCorePlugin.HALO_TEXTURE);
        if (breachRing == null) {
            breachRing = BreachCorePlugin.loadRing();
        }
        if (halo == null || breachRing == null) {
            return;
        }
        pen.aroundCentre(piece, frame, piece.speed());
        breachCentre.set(pen.screenX(), pen.screenY());
        float haloDiameter = 2f * piece.size() * frame.radius * pen.scale();
        BreachCorePlugin.drawCore(halo, breachRing, breachCentre, haloDiameter / BreachCorePlugin.HALO_SIZE, frame.alpha, frame.elapsedSeconds);
    }
}
