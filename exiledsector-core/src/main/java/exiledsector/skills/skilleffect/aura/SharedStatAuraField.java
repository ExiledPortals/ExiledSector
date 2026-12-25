package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class SharedStatAuraField extends AuraField<SharedStatAuraListener> {

    private static final String CUSTOM_DATA_KEY = "exiledSector_sharedStatAuraField";

    private final Map<SharedStat, AppliedAuraValues> appliedByStat = new EnumMap<>(SharedStat.class);

    SharedStatAuraField() {
        super(true);
        for (SharedStat stat : SharedStat.values()) {
            appliedByStat.put(stat, new AppliedAuraValues(Aura.withMagnitudeKey(stat.magnitudeKey()), AppliedAuraValues.Change.EXACT));
        }
    }

    public static void register(SharedStatAuraListener source) {
        AuraField.register(source, CUSTOM_DATA_KEY, SharedStatAuraField.class, SharedStatAuraField::new);
    }

    @Override
    void update(float elapsedSeconds) {
        appliedByStat.forEach((stat, applied) -> applied.update(strongestPerCoveredShip(sources, ENGINE_SHIPS_NEAR, stat), stat::remove, stat::apply));
    }

    static Map<ShipAPI, Float> strongestPerCoveredShip(List<SharedStatAuraListener> sources, ShipsNear shipsNear, SharedStat stat) {
        return strongestPerShip(sources, shipsNear, SharedStatAuraListener::range, source -> source.strengthOf(stat), SharedStatAuraField::isCoveredBy);
    }

    static boolean isCoveredBy(ShipAPI sourceShip, ShipAPI other) {
        return !other.isStationModule() && CombatQueries.isAlliedShipOrStrikecraftOfSide(sourceShip.getOwner(), other);
    }
}
