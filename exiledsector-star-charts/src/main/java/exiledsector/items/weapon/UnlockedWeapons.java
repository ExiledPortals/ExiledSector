package exiledsector.items.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterialFamilies;
import exiledsector.items.crafting.material.Nanoswarm;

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
        UnlockedWeaponImplicits.load();
        extendNanoswarms();
    }

    static void extendNanoswarms() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            CraftingMaterialFamilies.extend(nanoswarm, ItemType.WEAPON);
        }
    }

    public static void rebuildOwned() {
        if (Global.getSector() != null) {
            UnlockedWeaponSpecs.rebuildAll(ItemStore.get().owned());
        }
    }

    public static void onGameLoad() {
        SectorAPI sector = Global.getSector();
        if (sector != null) {
            UnlockedWeaponSaves.registerSpecs(ItemStore.get());
            UnlockedWeaponSaves.restore(sector);
        }
    }

    public static void beforeGameSave() {
        UnlockedWeaponSaves.stripBeforeSave(Global.getSector());
    }

    public static void afterGameSave() {
        UnlockedWeaponSaves.restore(Global.getSector());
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
