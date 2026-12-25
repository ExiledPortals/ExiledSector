package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.WeaponTypeStats;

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
        MutableStat typed = WeaponTypeStats.damage(stats, weapon.getType());
        return typed == null ? percent : percent + typed.getPercentMod();
    }

    static float ammoPercent(ShipAPI ship, WeaponAPI weapon) {
        StatBonus typed = WeaponTypeStats.ammo(ship.getMutableStats(), weapon.getType());
        return typed == null ? 0f : typed.getPercentMod();
    }

    static float ammoRegenerationPercent(ShipAPI ship, WeaponAPI weapon) {
        MutableStat typed = WeaponTypeStats.ammoRegeneration(ship.getMutableStats(), weapon.getType());
        return typed == null ? 0f : typed.getPercentMod();
    }
}
