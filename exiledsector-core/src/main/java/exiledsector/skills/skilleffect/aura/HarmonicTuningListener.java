package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class HarmonicTuningListener extends AuraSourceListener {

    static final String UPKEEP_PERCENT_KEY = "exiledSector_harmonicTuningUpkeepPercent";

    HarmonicTuningListener(ShipAPI ownerShip) {
        super(ownerShip);
        HarmonicTuningField.register(this);
    }

    float upkeepReductionPercent() {
        return unlessRetreating(hullScaledStrength(UPKEEP_PERCENT_KEY));
    }
}
