package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.ExiledSector;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedItemLines;
import exiledsector.items.unlocked.UnlockedItemLoan;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class UnlockedWeaponCombat implements ShipEffectSource {

    public static final UnlockedWeaponCombat INSTANCE = new UnlockedWeaponCombat();
    static final String INSTALLED_KEY = "exiledSector_unlockedWeaponLinesInstalled";

    private UnlockedWeaponCombat() {
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        install(ship, weaponUid -> UnlockedItemLoan.ownedByUid(UnlockedWeapon.class, weaponUid));
    }

    @Override
    public void afterModuleCreation(ShipEffectContext parentContext, ShipAPI module) {
        install(module, weaponUid -> UnlockedItemLoan.ownedByUid(UnlockedWeapon.class, weaponUid));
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
                installLines(ship, weapon, record);
            }
        }
        ship.setCustomData(INSTALLED_KEY, Boolean.TRUE);
    }

    private static void installLines(ShipAPI ship, WeaponAPI weapon, UnlockedWeapon record) {
        for (UnlockedItemLines.ModifierLine<UnlockedWeaponModifier> line : UnlockedItemLines.of(record, UnlockedWeaponModifier.class)) {
            UnlockedWeaponCombatLine combatLine = line.modifier().combatLine();
            if (combatLine != null) {
                combatLine.install(ship, weapon, line.value());
            }
        }
    }
}
