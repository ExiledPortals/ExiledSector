package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;

import java.util.List;
import java.util.Map;

final class HarmonicTuningField extends AuraField<HarmonicTuningListener> {

    static final float RANGE = 1500f;
    static final String MOD_ID = "exiledSector_harmonicTuning";
    private static final String CUSTOM_DATA_KEY = "exiledSector_harmonicTuningField";

    private final AppliedAuraValues appliedPercent = new AppliedAuraValues(AppliedAuraValues.Change.EXACT);

    HarmonicTuningField() {
        super(true);
    }

    public static void register(HarmonicTuningListener source) {
        AuraField.register(source, CUSTOM_DATA_KEY, HarmonicTuningField.class, HarmonicTuningField::new);
    }

    @Override
    void update(float elapsedSeconds) {
        appliedPercent.update(strongestPerTarget(sources, ENGINE_SHIPS_NEAR), HarmonicTuningField::remove, HarmonicTuningField::apply);
    }

    static void apply(ShipAPI target, float percent) {
        MutableShipStatsAPI stats = target.getMutableStats();
        stats.getShieldUpkeepMult().modifyPercent(MOD_ID, -percent);
        stats.getPhaseCloakUpkeepCostBonus().modifyPercent(MOD_ID, -percent);
    }

    static void remove(ShipAPI target) {
        MutableShipStatsAPI stats = target.getMutableStats();
        stats.getShieldUpkeepMult().unmodifyPercent(MOD_ID);
        stats.getPhaseCloakUpkeepCostBonus().unmodifyPercent(MOD_ID);
    }

    static Map<ShipAPI, Float> strongestPerTarget(List<HarmonicTuningListener> sources, ShipsNear shipsNear) {
        return strongestPerShip(sources, shipsNear, RANGE, HarmonicTuningListener::upkeepReductionPercent, CombatQueries::isAlliedShip);
    }
}
