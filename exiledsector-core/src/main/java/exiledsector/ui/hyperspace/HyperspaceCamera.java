package exiledsector.ui.hyperspace;

import exiledsector.skills.skilleffect.render.Fade;

import java.util.List;

public record HyperspaceCamera(float x, float y, float zoom) {

    public static final float ANCHOR_REACH = 1.7f;

    public static HyperspaceCamera fit(List<HyperspaceAnchor> anchors, float mapStarRadius, float viewWidth, float viewHeight,
                                       float margin, float labelSpace) {
        if (anchors.isEmpty()) {
            return new HyperspaceCamera(0f, 0f, 1f);
        }
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (HyperspaceAnchor anchor : anchors) {
            float reach = anchor.displayRadius(mapStarRadius, 1f) * ANCHOR_REACH;
            minX = Math.min(minX, anchor.x() - reach);
            maxX = Math.max(maxX, anchor.x() + reach);
            minY = Math.min(minY, anchor.y() - reach);
            maxY = Math.max(maxY, anchor.y() + reach);
        }
        float usableWidth = Math.max(1f, viewWidth - margin * 2f);
        float usableHeight = Math.max(1f, viewHeight - margin * 2f - labelSpace);
        float zoom = Math.min(usableWidth / Math.max(1f, maxX - minX), usableHeight / Math.max(1f, maxY - minY));
        float centreX = (minX + maxX) / 2f;
        float centreY = (minY - labelSpace / zoom + maxY) / 2f;
        return new HyperspaceCamera(centreX, centreY, zoom);
    }

    public static HyperspaceCamera fitAround(float centreX, float centreY, List<HyperspaceAnchor> anchors, float mapStarRadius, float viewWidth,
                                             float viewHeight, float margin, float labelSpace) {
        float halfWidth = 1f;
        float halfHeight = 1f;
        for (HyperspaceAnchor anchor : anchors) {
            float reach = anchor.displayRadius(mapStarRadius, 1f) * ANCHOR_REACH;
            halfWidth = Math.max(halfWidth, Math.abs(anchor.x() - centreX) + reach);
            halfHeight = Math.max(halfHeight, Math.abs(anchor.y() - centreY) + reach);
        }
        float usableWidth = Math.max(1f, viewWidth - margin * 2f);
        float usableHeight = Math.max(1f, viewHeight - margin * 2f - labelSpace);
        float zoom = Math.min(usableWidth / (halfWidth * 2f), usableHeight / (halfHeight * 2f));
        return new HyperspaceCamera(centreX, centreY - labelSpace / zoom / 2f, zoom);
    }

    public HyperspaceCamera zoomedAbout(float pivotX, float pivotY, float newZoom) {
        float keep = zoom / newZoom;
        return new HyperspaceCamera(pivotX - (pivotX - x) * keep, pivotY - (pivotY - y) * keep, newZoom);
    }

    static HyperspaceCamera between(HyperspaceCamera from, HyperspaceCamera to, float t) {
        float zoom = (float) Math.exp(Math.log(from.zoom) + (Math.log(to.zoom) - Math.log(from.zoom)) * t);
        return new HyperspaceCamera(Fade.lerp(from.x, to.x, t), Fade.lerp(from.y, to.y, t), zoom);
    }
}
