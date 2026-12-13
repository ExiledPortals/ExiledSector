package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.shipsystem.FragmentSwarms;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;

import java.util.Map;

public final class FluxReservation {

    public static final String MOD_ID = "exiledSector_fluxReservation";
    static final String EFFICIENCY_PERCENT_KEY = "exiledSector_fluxReservationEfficiencyPercent";
    static final String FRAGMENTS_KEY = "exiledSector_aurasReserveFragments";
    public static final float LIMIT_PERCENT = 100f;
    private static final float ROUNDING_SLACK_PERCENT = 0.001f;

    private FluxReservation() {
    }

    public static void apply(MutableShipStatsAPI stats, Map<SkillEffect, Float> totals) {
        float reservedPercent = reservedPercent(totals);
        if (reservedPercent <= 0f) {
            return;
        }
        float keptShare = SkillEffectSupport.reductionMult(reservedPercent);
        if (reservesFragments(totals, stats.getVariant())) {
            stats.getDynamic().getMod(FragmentSwarms.SIZE_MOD_ID).modifyMult(MOD_ID, keptShare);
        } else {
            stats.getFluxCapacity().modifyMult(MOD_ID, keptShare);
        }
    }

    public static boolean reservesFragments(Map<SkillEffect, Float> totals, ShipVariantAPI variant) {
        return totals.getOrDefault(AuraSkillEffect.AURAS_RESERVE_FRAGMENTS, 0f) > 0f && FragmentSwarms.hasSwarmHullMod(variant);
    }

    public static float reservedPercent(Map<SkillEffect, Float> totals) {
        float efficiencyPercent = totals.getOrDefault(AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, 0f);
        float reservedPercent = 0f;
        for (Aura aura : Aura.values()) {
            if (aura.reserves() && aura.isPresentIn(totals)) {
                reservedPercent += share(AuraReservations.percentOf(aura), efficiencyPercent);
            }
        }
        return reservedPercent;
    }

    public static boolean exceedsLimit(float reservedPercent) {
        return reservedPercent > LIMIT_PERCENT + ROUNDING_SLACK_PERCENT;
    }

    public static boolean pushesOverLimit(float reservedPercentBefore, float reservedPercentAfter) {
        return exceedsLimit(reservedPercentAfter) && reservedPercentAfter > reservedPercentBefore + ROUNDING_SLACK_PERCENT;
    }

    public static boolean affectsReservedPercent(SkillEffect effect) {
        Aura aura = Aura.withMainEffect(effect);
        return aura != null && aura.reserves() || effect == AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT
                || effect == SpecialSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT_PER_MIDLINE_AFFINITY;
    }

    static float share(float basePercent, float efficiencyPercent) {
        if (efficiencyPercent < 0f) {
            return basePercent * SkillEffectSupport.multFrom(-efficiencyPercent);
        }
        return basePercent / SkillEffectSupport.multFrom(efficiencyPercent);
    }
}
