package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class HarmonicTuningListener extends AuraSourceListener {

    static final String UPKEEP_PERCENT_KEY = "exiledSector_harmonicTuningUpkeepPercent";

    HarmonicTuningListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        HarmonicTuningField.register(this);
    }

    @Override
    float range() {
        return WHOLE_BATTLE;
    }

    float upkeepReductionPercent() {
        return unlessRetreating(hullScaledStrength(UPKEEP_PERCENT_KEY));
    }
}
