package exiledsector.items.weapon;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedCatalogue;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.loot.DropType;

public final class UnlockedWeaponCatalogue implements UnlockedCatalogue {

    public static final UnlockedWeaponCatalogue INSTANCE = new UnlockedWeaponCatalogue();

    private UnlockedWeaponCatalogue() {
    }

    @Override
    public ItemType itemType() {
        return ItemType.WEAPON;
    }

    @Override
    public DropType dropType() {
        return DropType.UNLOCKED_WEAPON;
    }

    @Override
    public String commonId() {
        return UnlockedWeaponDefinitions.COMMON_ID;
    }

    @Override
    public String rareId() {
        return UnlockedWeaponDefinitions.RARE_ID;
    }

    @Override
    public ItemDefinition forBase(ItemDefinition definition, String baseId) {
        return WeaponModifierPool.forBaseWeapon(definition, baseId);
    }

    @Override
    public String uniqueBaseId(String definitionId) {
        return UnlockedWeaponDefinitions.uniqueBaseWeaponId(definitionId);
    }

    @Override
    public UnlockedItem add(ItemStore store, ItemData itemData, String baseId) {
        return UnlockedWeapons.add(store, itemData, baseId);
    }
}
