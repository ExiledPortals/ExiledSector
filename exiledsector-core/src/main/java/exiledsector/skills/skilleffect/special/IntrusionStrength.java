package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Stats;

import java.util.Set;

final class IntrusionStrength {

    static final float BASE_ECM_RATING = 10f;
    static final float MIN_EFFECTIVENESS = 0.35f;
    static final float MAX_EFFECTIVENESS = 2f;
    static final Set<String> VULNERABLE_DMODS = Set.of("faulty_auto", HullMods.ILL_ADVISED, HullMods.GLITCHED_SENSORS,
            HullMods.FRAGILE_SUBSYSTEMS, HullMods.MALFUNCTIONING_COMMS);

    private static final float CIVILIAN_ECM_PENALTY = 3f;
    private static final float WEAK_EFFECTIVENESS = 0.65f;
    private static final float STRONG_EFFECTIVENESS = 1.35f;

    private IntrusionStrength() {
    }

    static float ecmRating(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(Stats.ELECTRONIC_WARFARE_FLAT);
    }

    static float effectiveness(ShipAPI attacker, ShipAPI target, float penetration) {
        float attackerRating = ecmRating(attacker) + BASE_ECM_RATING - subsystemPenalty(attacker.getVariant());
        float defenderRating = ecmRating(target) / penetration + BASE_ECM_RATING - subsystemPenalty(target.getVariant());
        float eccmFactor = eccmFactor(target.getMutableStats().getDynamic().getValue(Stats.ELECTRONIC_WARFARE_PENALTY_MULT), penetration);
        return effectiveness(attackerRating, defenderRating, eccmFactor);
    }

    static float effectiveness(float attackerRating, float defenderRating, float eccmFactor) {
        float effectiveness = Math.max(1f, attackerRating) / Math.max(1f, defenderRating) * eccmFactor;
        return Math.max(MIN_EFFECTIVENESS, Math.min(MAX_EFFECTIVENESS, effectiveness));
    }

    static float eccmFactor(float defenderPenaltyMult, float penetration) {
        float factor = defenderPenaltyMult < 1f ? 1f - defenderPenaltyMult / penetration : defenderPenaltyMult;
        return Math.min(1f, factor);
    }

    static float subsystemPenalty(ShipVariantAPI variant) {
        float penalty = 0f;
        if (variant.hasHullMod(HullMods.CIVGRADE) && !variant.hasHullMod(HullMods.MILITARIZED_SUBSYSTEMS)) {
            penalty += CIVILIAN_ECM_PENALTY;
        }
        for (String hullMod : variant.getHullMods()) {
            if (VULNERABLE_DMODS.contains(hullMod)) {
                penalty++;
            }
        }
        return penalty;
    }

    static boolean isWeak(float effectiveness) {
        return effectiveness <= WEAK_EFFECTIVENESS;
    }

    static boolean isStrong(float effectiveness) {
        return effectiveness >= STRONG_EFFECTIVENESS;
    }
}
