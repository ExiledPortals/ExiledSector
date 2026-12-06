package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class SharedStatAuraListener extends AuraSourceListener {

    static final float RANGE = 1000f;

    SharedStatAuraListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        SharedStatAuraField.register(this);
    }

    @Override
    float range() {
        return auraRange(RANGE);
    }

    float strengthOf(SharedStat stat) {
        return unlessRetreating(hullScaledStrength(stat.magnitudeKey()));
    }
}
