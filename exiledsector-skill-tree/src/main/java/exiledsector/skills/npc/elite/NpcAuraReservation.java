package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.grant.NpcGrantAuras;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.aura.FluxReservation;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcAuraReservation {

    public static final float THRESHOLD_PERCENT = 15f;
    private static final Set<SkillEffect> AURA_SUPPORT_EFFECTS = Set.of(AuraSkillEffect.AURA_EFFECT_PERCENT,
            AuraSkillEffect.AURA_AREA_OF_EFFECT_PERCENT, AuraSkillEffect.AURA_AREA_OF_EFFECT_FLAT,
            AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT);

    private NpcAuraReservation() {
    }

    public static float reservedPercent(List<String> grantedAuraHullItemIds, Collection<SkillType> treeTypes, HullSize hullSize) {
        Map<SkillEffect, Float> totals = new HashMap<>();
        for (String hullItemId : grantedAuraHullItemIds) {
            addAll(totals, NpcGrantAuras.effects(hullItemId, hullSize));
        }
        for (SkillType treeType : treeTypes) {
            if (treeType != null) {
                addAll(totals, treeType.effectsFor(hullSize));
            }
        }
        return FluxReservation.reservedPercent(totals);
    }

    public static boolean overThreshold(float reservedPercent) {
        return reservedPercent > THRESHOLD_PERCENT;
    }

    public static boolean carriesReservingAura(SkillType type) {
        return type != null && type.hasAnyEffect(effect -> {
            Aura aura = Aura.withMainEffect(effect);
            return aura != null && aura.reserves();
        });
    }

    public static float reservationEfficiency(SkillType type, HullSize hullSize) {
        float efficiency = 0f;
        if (type == null) {
            return efficiency;
        }
        for (SkillTypeEffect typeEffect : type.effectsFor(hullSize)) {
            if (typeEffect.effect() == AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT) {
                efficiency += typeEffect.magnitude();
            }
        }
        return efficiency;
    }

    public static boolean supportsAuras(SkillType type) {
        if (type == null) {
            return false;
        }
        for (SkillTypeEffect typeEffect : type.getEffects()) {
            if (AURA_SUPPORT_EFFECTS.contains(typeEffect.effect()) && typeEffect.magnitude() > 0f) {
                return true;
            }
        }
        return false;
    }

    private static void addAll(Map<SkillEffect, Float> totals, List<SkillTypeEffect> effects) {
        for (SkillTypeEffect typeEffect : effects) {
            totals.merge(typeEffect.effect(), typeEffect.magnitude(), Float::sum);
        }
    }
}
