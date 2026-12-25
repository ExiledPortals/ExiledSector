package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.StatFloors;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class HarmonicTuningField extends AuraField<HarmonicTuningListener> {

    static final String MOD_ID = "exiledSector_harmonicTuning";
    private static final String CUSTOM_DATA_KEY = "exiledSector_harmonicTuningField";

    private final AppliedAuraValues appliedPercent = new AppliedAuraValues(Aura.HARMONIC_TUNING, AppliedAuraValues.Change.EXACT);

    HarmonicTuningField() {
        super(true);
    }

    public static void register(HarmonicTuningListener source) {
        AuraField.register(source, CUSTOM_DATA_KEY, HarmonicTuningField.class, HarmonicTuningField::new);
    }

    @Override
    void update(float elapsedSeconds) {
        CombatEngineAPI engine = Global.getCombatEngine();
        List<ShipAPI> ships = engine == null ? List.of() : engine.getShips();
        appliedPercent.update(strongestPerTarget(sources, ships), HarmonicTuningField::remove, HarmonicTuningField::apply);
    }

    static void apply(ShipAPI target, float percent) {
        MutableShipStatsAPI stats = target.getMutableStats();
        stats.getShieldUpkeepMult().modifyPercent(MOD_ID, -percent);
        stats.getPhaseCloakUpkeepCostBonus().modifyPercent(MOD_ID, -percent);
        StatFloors.floorPhaseCosts(stats);
    }

    static void remove(ShipAPI target) {
        MutableShipStatsAPI stats = target.getMutableStats();
        stats.getShieldUpkeepMult().unmodifyPercent(MOD_ID);
        stats.getPhaseCloakUpkeepCostBonus().unmodifyPercent(MOD_ID);
        StatFloors.floorPhaseCosts(stats);
    }

    static Map<ShipAPI, Float> strongestPerTarget(List<HarmonicTuningListener> sources, List<ShipAPI> ships) {
        Map<Integer, Float> strongestPerSide = new HashMap<>();
        for (HarmonicTuningListener source : sources) {
            float percent = source.upkeepReductionPercent();
            if (percent > 0f) {
                strongestPerSide.merge(source.source().getOwner(), percent, Float::max);
            }
        }
        Map<ShipAPI, Float> tuning = new IdentityHashMap<>();
        for (Map.Entry<Integer, Float> side : strongestPerSide.entrySet()) {
            if (sierraDeployed(side.getKey(), ships)) {
                for (ShipAPI ship : ships) {
                    if (CombatQueries.isAlliedShipOrStrikecraftOfSide(side.getKey(), ship)) {
                        tuning.put(ship, side.getValue());
                    }
                }
            }
        }
        return tuning;
    }

    private static boolean sierraDeployed(int side, List<ShipAPI> ships) {
        for (ShipAPI ship : ships) {
            if (CombatQueries.isAlliedShipOfSide(side, ship) && SecretsOfTheFrontierCompat.isSierra(ship.getCaptain())) {
                return true;
            }
        }
        return false;
    }
}
