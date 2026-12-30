package exiledsector.ui;

import exiledsector.skills.skilleffect.render.Fade;

public final class SmoothZoom {

    public static final float MAX_ZOOM = 2.5f;
    public static final float MIN_ZOOM = 0.1f;
    static final float STEP = 1.1f;
    static final float RESPONSE_PER_SECOND = 12f;
    private static final float SNAP_LOG_DISTANCE = 0.0005f;

    private final float minZoom;
    private final float maxZoom;
    private float currentZoom;
    private float zoomTarget;

    public SmoothZoom(float zoom, float minZoom, float maxZoom) {
        this.minZoom = minZoom;
        this.maxZoom = maxZoom;
        currentZoom = zoom;
        zoomTarget = zoom;
    }

    public float current() {
        return currentZoom;
    }

    public void scroll(boolean in) {
        zoomTarget = in ? Math.min(maxZoom, zoomTarget * STEP) : Math.max(minZoom, zoomTarget / STEP);
    }

    public static float panAbout(float pan, float pivot, float zoomRatio) {
        return Fade.lerp(pivot, pan, zoomRatio);
    }

    public boolean isSettledAtMinimum() {
        return currentZoom == minZoom && zoomTarget == minZoom;
    }

    public void jumpTo(float zoom) {
        currentZoom = zoom;
        zoomTarget = zoom;
    }

    public void aimAt(float zoom) {
        zoomTarget = Math.max(minZoom, Math.min(maxZoom, zoom));
    }

    /*
     * @sps smooth-zoom.advance
     * @what Ease the current zoom toward its target by exponentially reducing their logarithmic distance.
     * @params amount - Elapsed time in seconds.
     * @pre Both zoom levels must be positive and elapsed time nonnegative for convergence.
     * @sideEffects Updates the current zoom while leaving the target unchanged.
     * @post Snaps to the target when the remaining absolute log distance falls below the snap threshold.
     */
    public void advance(float amount) {
        if (currentZoom == zoomTarget) {
            return;
        }
        float remaining = (float) (Math.log(currentZoom / zoomTarget) * Math.exp(-RESPONSE_PER_SECOND * amount));
        currentZoom = Math.abs(remaining) < SNAP_LOG_DISTANCE ? zoomTarget : zoomTarget * (float) Math.exp(remaining);
    }
}
