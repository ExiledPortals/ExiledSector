package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemLines;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.ExiledSector;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSource;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class UnlockedWeaponCombat implements ShipEffectSource {

    public static final UnlockedWeaponCombat INSTANCE = new UnlockedWeaponCombat();
    static final String INSTALLED_KEY = "exiledSector_unlockedWeaponLinesInstalled";

    private UnlockedWeaponCombat() {
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        install(ship, UnlockedWeaponCombat::ownedWeaponOrNull);
    }

    @Override
    public void afterModuleCreation(ShipEffectContext parentContext, ShipAPI module) {
        install(module, UnlockedWeaponCombat::ownedWeaponOrNull);
    }

    static void install(ShipAPI ship, Function<String, UnlockedWeapon> weaponsByUid) {
        if (ship != null && ExiledSector.domainEnabledFor(ItemType.WEAPON)) {
            installFrom(ship, weaponsByUid);
        }
    }

    static void installFrom(ShipAPI ship, Function<String, UnlockedWeapon> weaponsByUid) {
        if (ship.getCustomData().containsKey(INSTALLED_KEY)) {
            return;
        }
        Map<String, UnlockedWeapon> lookedUp = new HashMap<>();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            String weaponUid = UnlockedWeaponSpecs.uidOf(weapon.getId());
            UnlockedWeapon record = weaponUid == null ? null : lookedUp.computeIfAbsent(weaponUid, weaponsByUid);
            if (record != null) {
                installLines(ship, weapon, UnlockedItemLines.of(record));
            }
        }
        ship.setCustomData(INSTALLED_KEY, Boolean.TRUE);
    }

    private static void installLines(ShipAPI ship, WeaponAPI weapon, List<UnlockedItemLines.Line> lines) {
        for (UnlockedItemLines.Line line : lines) {
            if (line.effect() instanceof UnlockedWeaponModifier modifier && modifier.combatLine() != null) {
                modifier.combatLine().install(ship, weapon, line.value());
            }
        }
    }

    static UnlockedWeapon ownedWeaponOrNull(String weaponUid) {
        if (Global.getSector() == null) {
            return null;
        }
        for (Item item : ItemStore.get().owned()) {
            if (item instanceof UnlockedWeapon weapon && weaponUid.equals(weapon.weaponUid())) {
                return weapon;
            }
        }
        return null;
    }
}
