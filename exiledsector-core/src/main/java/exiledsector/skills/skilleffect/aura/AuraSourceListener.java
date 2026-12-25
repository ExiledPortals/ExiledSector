package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.combat.LiveCombat;
import exiledsector.skills.skilleffect.ParameterBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;

abstract class AuraSourceListener extends ShipCombatListener implements AuraField.Source, AdvanceableListener {

    static final String AURA_EFFECT_PERCENT_KEY = "exiledSector_auraEffectPercent";
    static final String AURA_AREA_OF_EFFECT_PERCENT_KEY = "exiledSector_auraAreaOfEffectPercent";
    static final String AURA_AREA_OF_EFFECT_FLAT_KEY = "exiledSector_auraAreaOfEffectFlat";
    static final String OWN_STRIKECRAFT_AT_ANY_DISTANCE_KEY = "exiledSector_aurasCoverOwnStrikecraftAtAnyDistance";
    static final float WHOLE_BATTLE = Float.POSITIVE_INFINITY;

    private boolean connectedInCombat;

    AuraSourceListener(ShipAPI ownerShip) {
        super(ownerShip);
        AuraVisuals.register(this);
    }

    void registerField() {
    }

    void advanceAura(float amount) {
    }

    @Override
    public final void advance(float amount) {
        if (!connectedInCombat && LiveCombat.engineOrNull() != null) {
            connectedInCombat = true;
            AuraVisuals.register(this);
            registerField();
        }
        advanceAura(amount);
    }

    @Override
    public final ShipAPI source() {
        return ownerShip;
    }

    abstract float range();

    @Override
    public final boolean coversOwnStrikecraftAtAnyDistance() {
        return magnitude(OWN_STRIKECRAFT_AT_ANY_DISTANCE_KEY) > 0f;
    }

    boolean auraActive() {
        return true;
    }

    final boolean projects(Aura aura) {
        if (ownerShip.isRetreating() || !auraActive() || auraEffectMult() <= 0f) {
            return false;
        }
        for (String magnitudeKey : aura.magnitudeKeys()) {
            if (magnitude(magnitudeKey) != 0f) {
                return true;
            }
        }
        return false;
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
