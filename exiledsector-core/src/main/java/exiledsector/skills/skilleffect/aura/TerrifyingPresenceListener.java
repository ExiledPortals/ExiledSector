package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

final class TerrifyingPresenceListener extends AuraSourceListener {

    static final String ACCURACY_PENALTY_PERCENT_KEY = "exiledSector_terrifyingPresenceAccuracyPenaltyPercent";
    static final String RANGE_PERCENT_KEY = "exiledSector_terrifyingPresenceRangePercent";

    TerrifyingPresenceListener(ShipAPI ownerShip) {
        super(ownerShip);
        registerField();
    }

    @Override
    void registerField() {
        TerrifyingPresenceField.register(this);
    }

    float accuracyPenalty() {
        return unlessRetreating(hullScaledStrength(ACCURACY_PENALTY_PERCENT_KEY) / 100f);
    }

    @Override
    float range() {
        return auraRange(TerrifyingPresenceField.RANGE, 0f, magnitude(RANGE_PERCENT_KEY));
    }

    static float range(float flatBonus, float increasePercent) {
        return scaledAuraRange(TerrifyingPresenceField.RANGE, flatBonus, increasePercent);
    }
}
