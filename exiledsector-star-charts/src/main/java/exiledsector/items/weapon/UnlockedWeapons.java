package exiledsector.items.weapon;

import com.fs.starfarer.api.Global;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;

public final class UnlockedWeapons {

    private UnlockedWeapons() {
    }

    public static void onApplicationLoad() {
        UnlockedWeaponSpecs.registerIndexed();
    }

    public static void loadItems() {
        UnlockedWeaponEligibility.load();
        UnlockedWeaponEffects.register();
        WeaponModifierPool.load();
        UnlockedWeaponDefinitions.load();
    }

    public static void rebuildOwned() {
        if (Global.getSector() != null) {
            UnlockedWeaponSpecs.rebuildAll(ItemStore.get().owned());
        }
    }

    public static UnlockedWeapon add(ItemStore store, ItemData itemData, String baseWeaponId) {
        ItemDefinition definition = itemData.definition();
        if (definition == null || definition.type() != ItemType.WEAPON) {
            return null;
        }
        String uniqueBaseWeaponId = UnlockedWeaponDefinitions.uniqueBaseWeaponId(definition.id());
        String boundBaseWeaponId = uniqueBaseWeaponId != null ? uniqueBaseWeaponId : baseWeaponId;
        if (!UnlockedWeaponEligibility.canWrap(UnlockedWeaponSpecs.baseSpec(boundBaseWeaponId))) {
            return null;
        }
        if (!(store.add(itemData) instanceof UnlockedWeapon weapon)) {
            return null;
        }
        weapon.bind(boundBaseWeaponId, UnlockedWeaponSpecs.newUid());
        if (!UnlockedWeaponSpecs.track(weapon)) {
            store.remove(weapon);
            return null;
        }
        return weapon;
    }
}
