package exiledsector.ui.stardust;

import exiledsector.skills.skilleffect.render.Fade;

import static exiledsector.ui.infestation.InfestationHash.TWO_PI;
import static exiledsector.ui.infestation.InfestationHash.between;
import static exiledsector.ui.infestation.InfestationHash.fraction;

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
        return between(DIMMEST_TWINKLE, BRIGHTEST_TWINKLE, Fade.pulse(atSeconds * mote.twinkleRate() + mote.twinklePhase()));
    }

    static float flash(StardustMote mote, float atSeconds) {
        float cycle = fraction(atSeconds / mote.flashSeconds() + mote.flashPhase());
        return cycle < FLASH_SHARE ? (float) Math.sin(Math.PI * cycle / FLASH_SHARE) : 0f;
    }
}
