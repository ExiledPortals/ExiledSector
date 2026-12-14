package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.impl.CoreAutofitPlugin;
import com.fs.starfarer.api.util.Misc;

import java.util.Set;

public final class NpcAutofitRules {

    static final float POORLY_GUIDED_ARC_LIMIT = 45f;
    static final float UNGUIDED_ARC_LIMIT = 20f;

    private NpcAutofitRules() {
    }

    public static boolean rangeAllows(WeaponSpecAPI desired, WeaponSpecAPI candidate) {
        boolean candidateShortRange = candidate.hasTag(CoreAutofitPlugin.SR);
        return !candidateShortRange || hints(desired).contains(AIHints.PD) || desired.hasTag(CoreAutofitPlugin.SR);
    }

    public static boolean arcAllows(WeaponSlotAPI slot, WeaponSpecAPI candidate) {
        Set<AIHints> hints = hints(candidate);
        boolean aimed = candidate.getType() == WeaponType.MISSILE || hints.contains(AIHints.STRIKE);
        if (!aimed || hints.contains(AIHints.DO_NOT_AIM)) {
            return true;
        }
        float offFront = Misc.getDistanceFromArc(slot.getAngle(), slot.getArc(), 0f);
        return offFront <= POORLY_GUIDED_ARC_LIMIT && (hints.contains(AIHints.GUIDED_POOR) || offFront <= UNGUIDED_ARC_LIMIT);
    }

    private static Set<AIHints> hints(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon.getAIHints();
        return hints == null ? Set.of() : hints;
    }
}
