package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.ParameterBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;

abstract class AuraSourceListener extends ShipCombatListener implements AuraField.Source {

    static final String AURA_EFFECT_PERCENT_KEY = "exiledSector_auraEffectPercent";
    static final String AURA_AREA_OF_EFFECT_PERCENT_KEY = "exiledSector_auraAreaOfEffectPercent";
    static final String AURA_AREA_OF_EFFECT_FLAT_KEY = "exiledSector_auraAreaOfEffectFlat";

    AuraSourceListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public final ShipAPI source() {
        return ownerShip;
    }

    final float unlessRetreating(float strength) {
        return ownerShip.isRetreating() ? 0f : strength;
    }

    final float strength(String magnitudeKey) {
        return magnitude(magnitudeKey) * auraEffectMult();
    }

    final float hullScaledStrength(String magnitudeKey) {
        return strength(magnitudeKey) * AuraHullScale.mult(ownerShip);
    }

    final float auraEffectMult() {
        return auraEffectMult(magnitude(AURA_EFFECT_PERCENT_KEY));
    }

    static float auraEffectMult(float effectIncreasePercent) {
        return Math.max(0f, SkillEffectSupport.multFrom(effectIncreasePercent));
    }

    final float auraRange(float baseRange) {
        return auraRange(baseRange, 0f, 0f);
    }

    final float auraRange(float baseRange, float flatBonus, float increasePercent) {
        return scaledAuraRange(baseRange, flatBonus + magnitude(AURA_AREA_OF_EFFECT_FLAT_KEY), increasePercent + magnitude(AURA_AREA_OF_EFFECT_PERCENT_KEY));
    }

    static float scaledAuraRange(float baseRange, float flatBonus, float increasePercent) {
        return ParameterBonus.increasedBy(ParameterBonus.plusFlat(baseRange, flatBonus), increasePercent);
    }
}
