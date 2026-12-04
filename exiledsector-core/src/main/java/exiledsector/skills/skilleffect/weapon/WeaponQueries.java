package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class WeaponQueries {

    private WeaponQueries() {
    }

    static boolean isAmmoLauncher(WeaponAPI weapon) {
        WeaponSlotAPI slot = weapon.getSlot();
        return weapon.getType() == WeaponAPI.WeaponType.MISSILE && weapon.usesAmmo() && !weapon.isDecorative()
                && slot != null && !slot.isSystemSlot() && !slot.isDecorative();
    }

    static List<WeaponAPI> matching(ShipAPI ship, Predicate<WeaponAPI> qualifies) {
        List<WeaponAPI> found = new ArrayList<>();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (qualifies.test(weapon)) {
                found.add(weapon);
            }
        }
        return found;
    }
}
