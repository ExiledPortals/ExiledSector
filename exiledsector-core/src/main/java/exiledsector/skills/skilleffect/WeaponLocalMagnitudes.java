package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.persistence.CombatData;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class WeaponLocalMagnitudes {

    static final String CUSTOM_DATA_KEY = "exiledSector_weaponLocalMagnitudes";

    private final Map<String, Map<String, Float>> magnitudesByWeaponId = new HashMap<>();

    private WeaponLocalMagnitudes() {
    }

    public static void add(ShipAPI ship, String weaponId, String magnitudeKey, float magnitude) {
        if (ship == null || weaponId == null || magnitudeKey == null || magnitude == 0f) {
            return;
        }
        WeaponLocalMagnitudes local = CombatData.getOrCreate(ship, CUSTOM_DATA_KEY, WeaponLocalMagnitudes.class, WeaponLocalMagnitudes::new);
        local.magnitudesByWeaponId.computeIfAbsent(weaponId, id -> new HashMap<>()).merge(magnitudeKey, magnitude, Float::sum);
    }

    public static float of(ShipAPI ship, WeaponAPI weapon, String magnitudeKey) {
        WeaponLocalMagnitudes local = on(ship);
        if (local == null || weapon == null) {
            return 0f;
        }
        Map<String, Float> weaponMagnitudes = local.magnitudesByWeaponId.get(weapon.getId());
        Float magnitude = weaponMagnitudes == null ? null : weaponMagnitudes.get(magnitudeKey);
        return magnitude == null ? 0f : magnitude;
    }

    public static boolean any(ShipAPI ship, String magnitudeKey) {
        WeaponLocalMagnitudes local = on(ship);
        if (local == null) {
            return false;
        }
        for (Map<String, Float> weaponMagnitudes : local.magnitudesByWeaponId.values()) {
            if (weaponMagnitudes.containsKey(magnitudeKey)) {
                return true;
            }
        }
        return false;
    }

    public static Predicate<WeaponAPI> holding(ShipAPI ship, String magnitudeKey) {
        return weapon -> of(ship, weapon, magnitudeKey) != 0f;
    }

    private static WeaponLocalMagnitudes on(ShipAPI ship) {
        Map<String, Object> customData = ship == null ? null : ship.getCustomData();
        return customData != null && customData.get(CUSTOM_DATA_KEY) instanceof WeaponLocalMagnitudes local ? local : null;
    }
}
