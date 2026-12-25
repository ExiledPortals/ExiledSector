package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class TerrifyingPresenceField extends AuraField<TerrifyingPresenceListener> {

    static final float RANGE = 1000f;
    static final String MOD_ID = "exiledSector_terrifyingPresence";
    private static final String CUSTOM_DATA_KEY = "exiledSector_terrifyingPresenceField";
    private static final StatTarget AUTOFIRE_ACCURACY_PENALTY = StatTarget.scaled(StatTarget.liveStat(MutableShipStatsAPI::getAutofireAimAccuracy), -1f);

    private final AppliedAuraValues appliedPenalty = new AppliedAuraValues(Aura.TERRIFYING_PRESENCE, AppliedAuraValues.Change.EXACT);

    TerrifyingPresenceField() {
        super(true);
    }

    public static void register(TerrifyingPresenceListener source) {
        AuraField.register(source, CUSTOM_DATA_KEY, TerrifyingPresenceField.class, TerrifyingPresenceField::new);
    }

    @Override
    void update(float elapsedSeconds) {
        appliedPenalty.update(penaltyPerTarget(sources, ENGINE_SHIPS_NEAR), AUTOFIRE_ACCURACY_PENALTY, StatMode.FLAT, MOD_ID);
    }

    static Map<ShipAPI, Float> penaltyPerTarget(List<TerrifyingPresenceListener> sources, ShipsNear shipsNear) {
        Map<ShipAPI, Float> penalties = new IdentityHashMap<>();
        for (TerrifyingPresenceListener source : sources) {
            float penalty = source.accuracyPenalty();
            if (penalty <= 0f) {
                continue;
            }
            ShipAPI sourceShip = source.source();
            float range = source.range();
            for (ShipAPI target : shipsNear.find(sourceShip, range, other -> CombatQueries.isAliveNotHulk(other)
                    && CombatQueries.isHostile(sourceShip, other)
                    && CombatQueries.withinRadius(other.getLocation(), sourceShip.getLocation(), range))) {
                penalties.merge(target, penalty, Float::sum);
            }
        }
        return penalties;
    }
}
