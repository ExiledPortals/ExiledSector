package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.plan.NpcPlanRange;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public enum NpcPaletteLean implements NpcPaletteBias {

    LONG_RANGE(NpcPaletteLean::isLongRange),
    SHORT_RANGE(NpcPaletteLean::isShortRange),
    POINT_DEFENSE(NpcPaletteLean::isPointDefense),
    STRIKE(NpcPaletteLean::isStrike);

    static final float SHORT_RANGE_MAX = 500f;
    static final int FAVOURED = 1;
    private static final Map<String, NpcPaletteLean> LEAN_BY_JOB = Map.of(
            "artillery", LONG_RANGE,
            NpcShipJobs.SUPPORT, POINT_DEFENSE,
            "escort", POINT_DEFENSE,
            "strike", STRIKE,
            "distraction", STRIKE);

    private final Predicate<WeaponSpecAPI> favoured;

    NpcPaletteLean(Predicate<WeaponSpecAPI> favoured) {
        this.favoured = favoured;
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        return weapon != null && favoured.test(weapon) ? FAVOURED : NEUTRAL;
    }

    public static NpcPaletteLean forJob(String jobId, boolean safetyOverridesBuild) {
        if (safetyOverridesBuild) {
            return SHORT_RANGE;
        }
        return jobId == null ? null : LEAN_BY_JOB.get(jobId);
    }

    private static boolean isLongRange(WeaponSpecAPI weapon) {
        return NpcPlanRange.LONG.holds(weapon.getMaxRange());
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
