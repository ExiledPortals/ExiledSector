package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.Map;

public final class FluxReservation {

    public static final String MOD_ID = "exiledSector_fluxReservation";
    static final String EFFICIENCY_PERCENT_KEY = "exiledSector_fluxReservationEfficiencyPercent";
    public static final float MAX_RESERVED_PERCENT = 80f;

    private FluxReservation() {
    }

    public static void apply(MutableShipStatsAPI stats, Map<SkillEffect, Float> totals) {
        float reservedPercent = reservedPercent(totals);
        if (reservedPercent > 0f) {
            stats.getFluxCapacity().modifyMult(MOD_ID, 1f - reservedPercent / 100f);
        }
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
