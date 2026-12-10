package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.AmmoTrackerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.List;

final class SynergyWeapons {

    private static final float MIN_COOLDOWN_SECONDS = 0.00000001f;

    private SynergyWeapons() {
    }

    static boolean isSynergy(WeaponAPI weapon) {
        WeaponSpecAPI spec = weapon.getSpec();
        return weapon.getType() == WeaponType.SYNERGY
                || spec != null && (spec.getType() == WeaponType.SYNERGY || spec.getMountType() == WeaponType.SYNERGY);
    }

    static boolean isSynergyOrInSynergyMount(WeaponAPI weapon) {
        WeaponSlotAPI slot = weapon.getSlot();
        return isSynergy(weapon) || slot != null && slot.getWeaponType() == WeaponType.SYNERGY;
    }

    static boolean isMissile(WeaponAPI weapon) {
        WeaponSpecAPI spec = weapon.getSpec();
        return weapon.getType() == WeaponType.MISSILE
                || spec != null && (spec.getType() == WeaponType.MISSILE || spec.getMountType() == WeaponType.MISSILE);
    }

    static boolean isSustainedBeam(WeaponAPI weapon) {
        return weapon.isBeam() && !weapon.isBurstBeam();
    }

    static void hasten(List<WeaponAPI> weapons, float amount, float extraRate, boolean reloadsToo) {
        if (extraRate <= 0f) {
            return;
        }
        for (WeaponAPI weapon : weapons) {
            if (!isSustainedBeam(weapon)) {
                hastenCooldown(weapon, amount, extraRate);
            }
            if (reloadsToo) {
                hastenReload(weapon, amount, extraRate);
            }
        }
    }

    static void hastenCooldown(WeaponAPI weapon, float amount, float extraRate) {
        float cooldownRemaining = weapon.getCooldownRemaining();
        if (cooldownRemaining > 0f && !weapon.isInBurst()) {
            weapon.setRemainingCooldownTo(Math.max(MIN_COOLDOWN_SECONDS, cooldownRemaining - amount * extraRate));
        }
    }

    static void hastenReload(WeaponAPI weapon, float amount, float extraRate) {
        AmmoTrackerAPI ammo = weapon.getAmmoTracker();
        if (ammo == null || ammo.getReloadProgress() <= 0f || ammo.getReloadSize() <= 0f) {
            return;
        }
        float progressPerSecond = ammo.getAmmoPerSecond() * ammoRegenMult(weapon) / ammo.getReloadSize();
        if (progressPerSecond > 0f) {
            ammo.setReloadProgress(ammo.getReloadProgress() + amount * progressPerSecond * extraRate);
        }
    }

    static float ammoRegenMult(WeaponAPI weapon) {
        ShipAPI ship = weapon.getShip();
        WeaponSpecAPI spec = weapon.getSpec();
        if (ship == null || spec == null) {
            return 1f;
        }
        MutableShipStatsAPI stats = ship.getMutableStats();
        return switch (spec.getType()) {
            case BALLISTIC -> stats.getBallisticAmmoRegenMult().getModifiedValue();
            case ENERGY -> stats.getEnergyAmmoRegenMult().getModifiedValue();
            case MISSILE -> stats.getMissileAmmoRegenMult().getModifiedValue();
            default -> 1f;
        };
    }
}
