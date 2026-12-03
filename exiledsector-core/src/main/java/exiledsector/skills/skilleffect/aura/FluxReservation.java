package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.shipsystem.FragmentSwarms;

import java.util.Map;

public final class FluxReservation {

    public static final String MOD_ID = "exiledSector_fluxReservation";
    static final String EFFICIENCY_PERCENT_KEY = "exiledSector_fluxReservationEfficiencyPercent";
    static final String FRAGMENTS_KEY = "exiledSector_aurasReserveFragments";
    public static final float MAX_RESERVED_PERCENT = 80f;

    private FluxReservation() {
    }

    public static void apply(MutableShipStatsAPI stats, Map<SkillEffect, Float> totals) {
        float reservedPercent = reservedPercent(totals);
        if (reservedPercent <= 0f) {
            return;
        }
        float keptShare = 1f - reservedPercent / 100f;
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
        return Math.min(MAX_RESERVED_PERCENT, reservedPercent);
    }

    static float share(float basePercent, float efficiencyPercent) {
        if (efficiencyPercent < 0f) {
            return basePercent * SkillEffectSupport.multFrom(-efficiencyPercent);
        }
        return basePercent / SkillEffectSupport.multFrom(efficiencyPercent);
    }
}
