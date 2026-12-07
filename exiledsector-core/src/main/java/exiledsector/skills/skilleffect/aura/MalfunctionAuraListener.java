package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class MalfunctionAuraListener extends AuraSourceListener {

    static final String MALFUNCTION_PERCENT_KEY = "exiledSector_malfunctionAuraPercent";

    MalfunctionAuraListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        MalfunctionAuraField.register(this);
    }

    @Override
    float range() {
        return auraRange(MalfunctionAuraField.RANGE);
    }

    float malfunctionPercent() {
        return unlessRetreating(hullScaledStrength(MALFUNCTION_PERCENT_KEY));
    }
}
