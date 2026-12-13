package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;

public enum NpcWeaponFamily {
    BALLISTIC,
    NON_BEAM_ENERGY,
    BEAM,
    MISSILE;

    public static NpcWeaponFamily of(WeaponType weaponType, boolean beam, boolean missileLike, DamageType damageType) {
        NpcWeaponFamily projectileFamily = projectileFamilyOf(weaponType, missileLike, damageType);
        if (projectileFamily == null) {
            return null;
        }
        return beam ? BEAM : projectileFamily;
    }

    private static NpcWeaponFamily projectileFamilyOf(WeaponType weaponType, boolean missileLike, DamageType damageType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> BALLISTIC;
            case ENERGY -> NON_BEAM_ENERGY;
            case MISSILE -> MISSILE;
            case COMPOSITE -> missileLike ? MISSILE : BALLISTIC;
            case SYNERGY -> missileLike ? MISSILE : NON_BEAM_ENERGY;
            case HYBRID -> gunFamilyByDamageType(damageType);
            case UNIVERSAL -> missileLike ? MISSILE : gunFamilyByDamageType(damageType);
            default -> null;
        };
    }

    private static NpcWeaponFamily gunFamilyByDamageType(DamageType damageType) {
        return damageType == DamageType.ENERGY ? NON_BEAM_ENERGY : BALLISTIC;
    }
}
