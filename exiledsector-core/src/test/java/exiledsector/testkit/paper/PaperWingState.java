package exiledsector.testkit.paper;

import java.util.ArrayList;
import java.util.List;

final class PaperWingState {

    private static final float NOT_REPLACING = -1f;

    final PaperWing wing;
    final PaperCombatant carrier;
    final List<PaperCombatant> fighters = new ArrayList<>();
    float replacementRate = 1f;
    private float replacementLeft = NOT_REPLACING;

    PaperWingState(PaperWing wing, PaperCombatant carrier) {
        this.wing = wing;
        this.carrier = carrier;
    }

    boolean underStrength() {
        return fighters.size() < wing.fighters();
    }

    boolean replacing() {
        return replacementLeft != NOT_REPLACING;
    }

    boolean advanceReplacement(float seconds, float sharedRate, boolean progressing) {
        boolean working = underStrength();
        if (working && !replacing()) {
            replacementLeft = wing.refitSeconds();
        }
        if (working) {
            replacementRate -= PaperRules.FIGHTER_RATE_CHANGE_PER_SECOND * seconds;
        } else {
            replacementRate += PaperRules.FIGHTER_RATE_CHANGE_PER_SECOND * seconds;
        }
        replacementRate = Math.max(PaperRules.MIN_FIGHTER_REPLACEMENT_RATE, Math.min(1f, replacementRate));
        if (!working || !progressing) {
            return false;
        }
        replacementLeft -= seconds * sharedRate;
        if (replacementLeft <= 0f) {
            replacementLeft = NOT_REPLACING;
            return true;
        }
        return false;
    }
}
