package exiledsector.ui.node;

import exiledsector.skills.SkillNode;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.skills.radius.NodeRadiusCache;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.TreeLayers;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.belt.RadiusBand;
import exiledsector.ui.util.GlScope;
import exiledsector.ui.util.HoloShapes;
import exiledsector.ui.util.UnitCircle;

import java.awt.Color;

public final class NodeRadiusRingRenderer {

    private static final UnitCircle RING_CIRCLE = UnitCircle.of(128);
    private static final Color RING_COLOR = SkillTreePanelStyle.GLOW_COLOR;
    private static final float RING_FILL_ALPHA = 0.06f;
    private static final float RING_LINE_ALPHA = 0.8f;
    private static final float RING_LINE_THICKNESS = 2f;
    private static final float BAND_THICKNESS_SHARE = 0.09f;
    private static final float BAND_ALPHA = 0.55f;

    private SkillNode ringCentre;
    private float ringWorldRadius;
    private SkillNode socketedCentre;
    private float socketedWorldRadius;
    private Color socketedColor = RING_COLOR;
    private final RadiusBand band = new RadiusBand();

    public void setHighlightedRadius(SkillNode centre, RadiusSize size) {
        if (centre == null || size == null || NodeRadiusCache.isExcluded(centre)) {
            clearHighlightedRadius();
            return;
        }
        ringCentre = centre;
        ringWorldRadius = NodeRadii.distance(size);
    }

    public void clearHighlightedRadius() {
        ringCentre = null;
    }

    public void setSocketedRadius(SkillNode centre, RadiusSize size, Color color) {
        boolean shown = centre != null && size != null && !NodeRadiusCache.isExcluded(centre);
        socketedCentre = shown ? centre : null;
        socketedWorldRadius = shown ? NodeRadii.distance(size) : 0f;
        socketedColor = color == null ? RING_COLOR : color;
    }

    public void advance(float amount) {
        if (socketedCentre == null) {
            return;
        }
        band.advance(amount);
    }

    public void renderSocketed(TreeLayers layers) {
        if (socketedCentre == null) {
            return;
        }
        TreeViewport viewport = layers.viewportFor(socketedCentre);
        float layerAlpha = layers.alphaFor(socketedCentre);
        float screenRadius = socketedWorldRadius * viewport.zoom();
        if (layerAlpha <= 0f || screenRadius <= 0f) {
            return;
        }
        float centreX = viewport.screenX(socketedCentre.getOffsetX());
        float centreY = viewport.screenY(socketedCentre.getOffsetY());
        if (!viewport.isVisible(centreX, centreY, screenRadius)) {
            return;
        }
        band.draw(centreX, centreY, viewport.zoom(), socketedWorldRadius, socketedWorldRadius * BAND_THICKNESS_SHARE, socketedColor,
                BAND_ALPHA * layerAlpha);
    }

    public void render(TreeLayers layers) {
        if (ringCentre == null) {
            return;
        }
        TreeViewport viewport = layers.viewportFor(ringCentre);
        float ringAlpha = layers.alphaFor(ringCentre);
        float screenRadius = ringWorldRadius * viewport.zoom();
        if (ringAlpha <= 0f || screenRadius <= 0f) {
            return;
        }
        float centreX = viewport.screenX(ringCentre.getOffsetX());
        float centreY = viewport.screenY(ringCentre.getOffsetY());
        if (!viewport.isVisible(centreX, centreY, screenRadius)) {
            return;
        }
        try (GlScope scope = GlScope.flat()) {
            HoloShapes.disc(centreX, centreY, screenRadius, RING_CIRCLE, RING_COLOR, RING_FILL_ALPHA * ringAlpha);
            HoloShapes.circle(centreX, centreY, screenRadius, RING_CIRCLE, RING_COLOR, RING_LINE_THICKNESS, RING_LINE_ALPHA * ringAlpha);
        }
    }
}
