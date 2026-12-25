package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.PartDisableWatch;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.List;
import java.util.Map;

final class DisabledEnemyDamageField extends AuraField<DisabledEnemyDamageListener> {

    static final float RANGE = 1000f;
    static final String MOD_ID = "exiledSector_cascadingVulnerabilities";
    private static final String CUSTOM_DATA_KEY = "exiledSector_cascadingVulnerabilitiesField";

    private final AppliedAuraValues appliedPercent = new AppliedAuraValues(Aura.DISABLED_ENEMY_DAMAGE, AppliedAuraValues.Change.EXACT);

    DisabledEnemyDamageField() {
        super(true);
    }

    public static void register(DisabledEnemyDamageListener source) {
        AuraField.register(source, CUSTOM_DATA_KEY, DisabledEnemyDamageField.class, DisabledEnemyDamageField::new);
    }

    @Override
    void update(float elapsedSeconds) {
        appliedPercent.update(strongestPerTarget(sources, ENGINE_SHIPS_NEAR), StatTarget.DAMAGE_TAKEN, StatMode.PERCENT, MOD_ID);
    }

    static Map<ShipAPI, Float> strongestPerTarget(List<DisabledEnemyDamageListener> sources, ShipsNear shipsNear) {
        return strongestPerShip(sources, shipsNear, DisabledEnemyDamageListener::range, DisabledEnemyDamageListener::damageTakenPercent,
                (sourceShip, other) -> isHostileShip(sourceShip, other) && PartDisableWatch.hasDisabledPart(other));
    }
}
