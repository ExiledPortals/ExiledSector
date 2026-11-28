package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class DisabledEnemyDamageListener extends AuraSourceListener {

    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_cascadingVulnerabilitiesPercent";

    DisabledEnemyDamageListener(ShipAPI ownerShip) {
        super(ownerShip);
        DisabledEnemyDamageField.register(this);
    }

    float damageTakenPercent() {
        return unlessRetreating(magnitude(DAMAGE_TAKEN_PERCENT_KEY));
    }
}
