package exiledsector.ui.stardust;

import exiledsector.skills.skilleffect.render.Fade;

import java.util.List;

final class StardustCloud {

    private final List<StardustMote> motes;
    private boolean observed;
    private boolean allocatedTarget;
    private boolean fading;
    private float fadeLevel;
    private float screenCentreX;
    private float screenCentreY;
    private float screenRingRadius;
    private float drawnAlpha;

    StardustCloud(List<StardustMote> motes) {
        this.motes = List.copyOf(motes);
    }

    List<StardustMote> motes() {
        return motes;
    }

    boolean observe(boolean allocated) {
        if (!observed) {
            observed = true;
            allocatedTarget = allocated;
            fadeLevel = allocated ? 1f : 0f;
            return false;
        }
        if (allocated == allocatedTarget) {
            return false;
        }
        allocatedTarget = allocated;
        boolean startsFading = !fading;
        fading = true;
        return startsFading;
    }

    boolean advanceFade(float fadeStep) {
        fadeLevel = Fade.step(fadeLevel, allocatedTarget, fadeStep);
        fading = fadeLevel != (allocatedTarget ? 1f : 0f);
        return fading;
    }

    float fadeLevel() {
        return fadeLevel;
    }

    void placeOnScreen(float centreX, float centreY, float ringRadius, float alpha) {
        screenCentreX = centreX;
        screenCentreY = centreY;
        screenRingRadius = ringRadius;
        drawnAlpha = alpha;
    }

    float screenCentreX() {
        return screenCentreX;
    }

    float screenCentreY() {
        return screenCentreY;
    }

    float screenRingRadius() {
        return screenRingRadius;
    }

    float drawnAlpha() {
        return drawnAlpha;
    }
}
