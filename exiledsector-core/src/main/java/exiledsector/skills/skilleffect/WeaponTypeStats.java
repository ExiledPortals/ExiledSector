package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;

public final class WeaponTypeStats {

    private WeaponTypeStats() {
    }

    public static MutableStat damage(MutableShipStatsAPI stats, WeaponType weaponType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> stats.getBallisticWeaponDamageMult();
            case ENERGY -> stats.getEnergyWeaponDamageMult();
            case MISSILE -> stats.getMissileWeaponDamageMult();
            default -> null;
        };
    }

    public static MutableStat rateOfFire(MutableShipStatsAPI stats, WeaponType weaponType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> stats.getBallisticRoFMult();
            case ENERGY -> stats.getEnergyRoFMult();
            case MISSILE -> stats.getMissileRoFMult();
            default -> null;
        };
    }

    public static StatBonus ammo(MutableShipStatsAPI stats, WeaponType weaponType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> stats.getBallisticAmmoBonus();
            case ENERGY -> stats.getEnergyAmmoBonus();
            case MISSILE -> stats.getMissileAmmoBonus();
            default -> null;
        };
    }

    public static MutableStat ammoRegeneration(MutableShipStatsAPI stats, WeaponType weaponType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> stats.getBallisticAmmoRegenMult();
            case ENERGY -> stats.getEnergyAmmoRegenMult();
            case MISSILE -> stats.getMissileAmmoRegenMult();
            default -> null;
        };
    }

    public static StatBonus fluxCost(MutableShipStatsAPI stats, WeaponType weaponType) {
        if (weaponType == null) {
            return null;
        }
        return switch (weaponType) {
            case BALLISTIC -> stats.getBallisticWeaponFluxCostMod();
            case ENERGY -> stats.getEnergyWeaponFluxCostMod();
            case MISSILE -> stats.getMissileWeaponFluxCostMod();
            default -> null;
        };
    }
}
