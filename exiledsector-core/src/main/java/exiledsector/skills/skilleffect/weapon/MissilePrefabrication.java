package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.persistence.CombatData;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

final class MissilePrefabrication {

    private static final String STOCKED_WEAPONS_KEY = "exiledSector_prefabricatedMissileWeapons";

    private MissilePrefabrication() {
    }

    static void stock(ShipAPI ship, String modId, float reloadSeconds) {
        StockedWeapons stocked = stockedWeapons(ship);
        if (reloadSeconds <= 0f || !stocked.modIds.add(modId)) {
            return;
        }
        float regenMult = ship.getMutableStats().getMissileAmmoRegenMult().getModifiedValue();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (!qualifies(weapon)) {
                continue;
            }
            stocked.weapons.add(weapon);
            int extraAmmo = extraAmmo(weapon.getSpec(), reloadSeconds, regenMult);
            weapon.setMaxAmmo(weapon.getMaxAmmo() + extraAmmo);
            weapon.getAmmoTracker().setAmmo(weapon.getAmmo() + extraAmmo);
            weapon.getAmmoTracker().setAmmoPerSecond(weapon.getSpec().getAmmoPerSecond() * stocked.keptRegenShare);
        }
    }

    static void keepRegen(ShipAPI ship, float keptPercent) {
        StockedWeapons stocked = stockedWeapons(ship);
        stocked.keptRegenShare = Math.max(0f, keptPercent / 100f);
        for (WeaponAPI weapon : stocked.weapons) {
            weapon.getAmmoTracker().setAmmoPerSecond(weapon.getSpec().getAmmoPerSecond() * stocked.keptRegenShare);
        }
    }

    static boolean qualifies(WeaponAPI weapon) {
        return weapon.getType() == WeaponType.MISSILE && weapon.getSlot() != null && !weapon.getSlot().isBuiltIn() && weapon.usesAmmo()
                && weapon.getSpec().getAmmoPerSecond() > 0f;
    }

    static int extraAmmo(WeaponSpecAPI spec, float reloadSeconds, float regenMult) {
        float reloadSize = Math.max(1f, spec.getReloadSize());
        float ammo = spec.getAmmoPerSecond() * reloadSeconds * regenMult;
        return Math.round((float) Math.ceil(ammo / reloadSize) * reloadSize);
    }

    private static StockedWeapons stockedWeapons(ShipAPI ship) {
        return CombatData.getOrCreate(ship, STOCKED_WEAPONS_KEY, StockedWeapons.class, StockedWeapons::new);
    }

    private static final class StockedWeapons {
        private final Set<WeaponAPI> weapons = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<String> modIds = new HashSet<>();
        private float keptRegenShare;
    }
}
