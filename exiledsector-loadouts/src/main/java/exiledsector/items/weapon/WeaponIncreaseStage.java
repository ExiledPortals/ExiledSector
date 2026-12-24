package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;

final class WeaponIncreaseStage {

    private WeaponIncreaseStage() {
    }

    static float joinedMult(float shipPercent, float weaponPercent) {
        float shipStage = 100f + shipPercent;
        return shipStage <= 0f ? 1f : Math.max(0f, shipStage + weaponPercent) / shipStage;
    }

    static float damagePercent(ShipAPI ship, WeaponAPI weapon) {
        MutableShipStatsAPI stats = ship.getMutableStats();
        float percent = weapon.isBeam() ? stats.getBeamWeaponDamageMult().getPercentMod() : 0f;
        MutableStat typed = switch (weapon.getType()) {
            case BALLISTIC -> stats.getBallisticWeaponDamageMult();
            case ENERGY -> stats.getEnergyWeaponDamageMult();
            case MISSILE -> stats.getMissileWeaponDamageMult();
            default -> null;
        };
        return typed == null ? percent : percent + typed.getPercentMod();
    }

    static float ammoPercent(ShipAPI ship, WeaponAPI weapon) {
        MutableShipStatsAPI stats = ship.getMutableStats();
        StatBonus typed = switch (weapon.getType()) {
            case BALLISTIC -> stats.getBallisticAmmoBonus();
            case ENERGY -> stats.getEnergyAmmoBonus();
            case MISSILE -> stats.getMissileAmmoBonus();
            default -> null;
        };
        return typed == null ? 0f : typed.getPercentMod();
    }

    static float ammoRegenerationPercent(ShipAPI ship, WeaponAPI weapon) {
        MutableShipStatsAPI stats = ship.getMutableStats();
        MutableStat typed = switch (weapon.getType()) {
            case BALLISTIC -> stats.getBallisticAmmoRegenMult();
            case ENERGY -> stats.getEnergyAmmoRegenMult();
            case MISSILE -> stats.getMissileAmmoRegenMult();
            default -> null;
        };
        return typed == null ? 0f : typed.getPercentMod();
    }
}
