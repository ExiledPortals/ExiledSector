package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public enum NpcPaletteLean implements NpcPaletteBias {

    LONG_RANGE(NpcPaletteLean::isLongRange),
    SHORT_RANGE(NpcPaletteLean::isShortRange),
    POINT_DEFENSE(NpcPaletteLean::isPointDefense),
    STRIKE(NpcPaletteLean::isStrike);

    static final float LONG_RANGE_MIN = 900f;
    static final float SHORT_RANGE_MAX = 500f;
    static final int FAVOURED = 1;
    private static final Map<String, NpcPaletteLean> LEAN_BY_FIT_ROLE = Map.of(
            "artillery", LONG_RANGE,
            "support", POINT_DEFENSE,
            "skirmisher", STRIKE,
            "phase_striker", STRIKE,
            "missile", STRIKE);

    private final Predicate<WeaponSpecAPI> favoured;

    NpcPaletteLean(Predicate<WeaponSpecAPI> favoured) {
        this.favoured = favoured;
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        return weapon != null && favoured.test(weapon) ? FAVOURED : NEUTRAL;
    }

    public static NpcPaletteLean forFit(String fitRoleId, boolean safetyOverridesBuild) {
        if (safetyOverridesBuild) {
            return SHORT_RANGE;
        }
        return fitRoleId == null ? null : LEAN_BY_FIT_ROLE.get(fitRoleId);
    }

    private static boolean isLongRange(WeaponSpecAPI weapon) {
        return weapon.getMaxRange() >= LONG_RANGE_MIN;
    }

    private static boolean isShortRange(WeaponSpecAPI weapon) {
        return weapon.getMaxRange() <= SHORT_RANGE_MAX;
    }

    private static boolean isPointDefense(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon.getAIHints();
        return hints != null && (hints.contains(AIHints.PD) || hints.contains(AIHints.PD_ONLY) || hints.contains(AIHints.ANTI_FTR));
    }

    private static boolean isStrike(WeaponSpecAPI weapon) {
        Set<AIHints> hints = weapon.getAIHints();
        return hints != null && hints.contains(AIHints.STRIKE);
    }
}
