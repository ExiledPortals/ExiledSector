package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;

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
        float empPercent = localMagnitude(EMP_CONVERSION_KEY, weapon);
        if (empPercent > 0f && hitsShip) {
            hit.convertToEmp(null, Math.min(1f, empPercent / 100f));
        }
        for (DamageType type : DAMAGE_TYPES) {
            float conversionPercent = localMagnitude(CONVERSION_KEYS.get(type), weapon);
            if (conversionPercent > 0f) {
                hit.convert(null, type, Math.min(1f, conversionPercent / 100f));
            }
            float addedPercent = localMagnitude(ADDED_KEYS.get(type), weapon);
            if (addedPercent > 0f) {
                hit.gainDamage(type, addedPercent / 100f);
            }
        }
        float addedEmpPercent = localMagnitude(ADDED_EMP_KEY, weapon);
        if (addedEmpPercent > 0f && hitsShip) {
            hit.gainEmp(addedEmpPercent / 100f);
        }
    }
}
