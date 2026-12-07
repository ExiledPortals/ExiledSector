package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class AuxiliaryScreenListener extends AuraSourceListener {

    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_auxiliaryScreenDamageTakenPercent";
    static final String RANGE_FLAT_KEY = "exiledSector_auxiliaryScreenRangeBonus";

    AuxiliaryScreenListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        AuxiliaryScreenField.register(this);
    }

    @Override
    float range() {
        return auraRange(AuxiliaryScreenField.RANGE, magnitude(RANGE_FLAT_KEY), 0f);
    }

    static float range(float flatBonus, float increasePercent) {
        return scaledAuraRange(AuxiliaryScreenField.RANGE, flatBonus, increasePercent);
    }

    float damageTakenReductionPercent() {
        return unlessRetreating(Math.min(AuxiliaryScreenField.MAX_REDUCTION_PERCENT, strength(DAMAGE_TAKEN_PERCENT_KEY)));
    }
}
