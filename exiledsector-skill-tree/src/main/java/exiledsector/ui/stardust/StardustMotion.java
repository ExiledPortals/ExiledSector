package exiledsector.ui.stardust;

import exiledsector.skills.skilleffect.render.Fade;

import static exiledsector.skills.skilleffect.render.Fade.lerp;
import static exiledsector.ui.util.HoloShapes.TWO_PI;

final class StardustMotion {

    static final float DIMMEST_TWINKLE = 0.45f;
    static final float BRIGHTEST_TWINKLE = 1f;
    static final float FLASH_SHARE = 0.05f;

    private StardustMotion() {
    }

    static void place(StardustMote mote, float atSeconds, float[] offsetInRingRadii) {
        float sway = mote.swayRadians() * (float) Math.sin(atSeconds * mote.swayRate() + mote.swayPhase());
        float orbitAngle = mote.orbitPhase() + mote.orbitDirection() * TWO_PI * atSeconds / mote.orbitSeconds() + sway;
        float distance = mote.orbitShare() + mote.driftShare() * (float) Math.sin(atSeconds * mote.driftRate() + mote.driftPhase());
        offsetInRingRadii[0] = (float) Math.cos(orbitAngle) * distance;
        offsetInRingRadii[1] = (float) Math.sin(orbitAngle) * distance;
    }

    static float twinkle(StardustMote mote, float atSeconds) {
        return lerp(DIMMEST_TWINKLE, BRIGHTEST_TWINKLE, Fade.pulse(atSeconds * mote.twinkleRate() + mote.twinklePhase()));
    }

    static float flash(StardustMote mote, float atSeconds) {
        float cycle = Fade.cycle(atSeconds / mote.flashSeconds() + mote.flashPhase(), 1f);
        return cycle < FLASH_SHARE ? (float) Math.sin(Math.PI * cycle / FLASH_SHARE) : 0f;
    }
}
