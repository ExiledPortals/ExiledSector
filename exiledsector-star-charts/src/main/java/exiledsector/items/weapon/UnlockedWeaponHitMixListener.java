package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitMix;
import exiledsector.skills.skilleffect.HitMixListener;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;

import java.util.EnumMap;
import java.util.Map;

final class UnlockedWeaponHitMixListener extends HitMixListener {

    static final String EMP_CONVERSION_KEY = "exiledSector_unlockedWeaponEmpConversionPercent";
    static final String ADDED_EMP_KEY = "exiledSector_unlockedWeaponAddedEmpPercent";
    private static final Map<DamageType, String> CONVERSION_KEYS = keys("exiledSector_unlockedWeaponConversionPercent_");
    private static final Map<DamageType, String> ADDED_KEYS = keys("exiledSector_unlockedWeaponAddedDamagePercent_");
    private static final DamageType[] DAMAGE_TYPES = DamageType.values();

    UnlockedWeaponHitMixListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static String conversionKey(DamageType type) {
        return CONVERSION_KEYS.get(type);
    }

    static String addedKey(DamageType type) {
        return ADDED_KEYS.get(type);
    }

    private static Map<DamageType, String> keys(String prefix) {
        Map<DamageType, String> keysByType = new EnumMap<>(DamageType.class);
        for (DamageType type : DamageType.values()) {
            keysByType.put(type, prefix + type.name());
        }
        return keysByType;
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        WeaponAPI weapon = CombatQueries.weaponBehind(hit.param());
        if (weapon == null || weapon.getShip() != ownerShip) {
            return;
        }
        boolean hitsShip = hit.target() instanceof ShipAPI;
        float empPercent = local(weapon, EMP_CONVERSION_KEY);
        if (empPercent > 0f && hitsShip) {
            hit.convertToEmp(null, Math.min(1f, empPercent / 100f));
        }
        for (DamageType type : DAMAGE_TYPES) {
            float conversionPercent = local(weapon, CONVERSION_KEYS.get(type));
            if (conversionPercent > 0f) {
                hit.convert(null, type, Math.min(1f, conversionPercent / 100f));
            }
            float addedPercent = local(weapon, ADDED_KEYS.get(type));
            if (addedPercent > 0f) {
                hit.gainDamage(type, addedPercent / 100f);
            }
        }
        float addedEmpPercent = local(weapon, ADDED_EMP_KEY);
        if (addedEmpPercent > 0f && hitsShip) {
            hit.gainEmp(addedEmpPercent / 100f);
        }
    }

    private float local(WeaponAPI weapon, String key) {
        return WeaponLocalMagnitudes.of(ownerShip, weapon, key);
    }
}
