package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public record ConditionalStatEffect(StatMode mode, StatTarget target, String statKey, Predicate<ShipAPI> condition, boolean floorsDamageTaken,
                                    boolean lowerIsBetter) implements EffectBacking {

    private static final String ACTIVE_KEY_PREFIX = "exiledSector_conditionalActive_";
    private static final Map<String, String> ACTIVE_KEYS_BY_MOD_ID = new HashMap<>();

    public ConditionalStatEffect(StatMode mode, StatTarget target, String statKey, Predicate<ShipAPI> condition) {
        this(mode, target, statKey, condition, false, false);
    }

    public static ConditionalStatEffect damageTaken(StatMode mode, StatTarget target, String statKey, Predicate<ShipAPI> condition) {
        return new ConditionalStatEffect(mode, target, statKey, condition, mode == StatMode.PERCENT, true);
    }

    @Override
    public void advanceInCombat(ShipAPI ship, String modId, float magnitude) {
        boolean active = condition.test(ship);
        target.apply(ship.getMutableStats(), modId, mode, active ? magnitude : 0f);
        if (floorsDamageTaken && toggled(ship, modId, active)) {
            StatFloors.floorDamageTaken(ship.getMutableStats());
        }
    }

    private static boolean toggled(ShipAPI ship, String modId, boolean active) {
        Map<String, Object> customData = ship.getCustomData();
        if (customData == null) {
            return true;
        }
        String key = ACTIVE_KEYS_BY_MOD_ID.computeIfAbsent(modId, id -> ACTIVE_KEY_PREFIX + id);
        if (customData.get(key) instanceof Boolean wasActive && wasActive == active) {
            return false;
        }
        ship.setCustomData(key, active);
        return true;
    }

    @Override
    public boolean advancesInCombat() {
        return true;
    }

    @Override
    public boolean supportsTemporaryGating() {
        return false;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return mode.describeStat(magnitude, statKey);
    }
}
