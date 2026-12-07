package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class RateOfFireAuraListener extends AuraSourceListener {

    static final String RATE_OF_FIRE_PERCENT_KEY = "exiledSector_rateOfFireAuraPercent";

    RateOfFireAuraListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        RateOfFireAuraField.register(this);
    }

    @Override
    float range() {
        return auraRange(RateOfFireAuraField.RANGE);
    }

    float rateOfFirePenaltyPercent() {
        return unlessRetreating(hullScaledStrength(RATE_OF_FIRE_PERCENT_KEY));
    }
}
