package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class DisabledEnemyDamageListener extends AuraSourceListener {

    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_cascadingVulnerabilitiesPercent";

    DisabledEnemyDamageListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        DisabledEnemyDamageField.register(this);
    }

    @Override
    float range() {
        return auraRange(DisabledEnemyDamageField.RANGE);
    }

    float damageTakenPercent() {
        return unlessRetreating(hullScaledStrength(DAMAGE_TAKEN_PERCENT_KEY));
    }
}
