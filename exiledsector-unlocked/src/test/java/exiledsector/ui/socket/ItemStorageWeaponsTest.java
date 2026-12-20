package exiledsector.ui.socket;

import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.weapon.UnlockedWeaponDefinitions;
import exiledsector.items.weapon.UnlockedWeaponSupport;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStorageWeaponsTest {

    private final ItemStore store = new ItemStore();
    private Item weapon;

    @BeforeEach
    void storeItems() throws Exception {
        ItemTypes.register(UnlockedWeaponSupport.INSTANCE);
        UnlockedWeaponDefinitions.register(new JSONArray());
        weapon = store.add(new ItemData(UnlockedWeaponDefinitions.COMMON_ID, 1L));
    }

    @Test
    void theWeaponsChipShowsOnlyWeapons() {
        Set<HullItemType> noHullChips = Set.of();
        Set<ItemType> weaponsChosen = EnumSet.of(ItemType.WEAPON);

        assertTrue(ItemStoragePanel.showsItem(weapon, false, false, noHullChips, Set.of()));
        assertTrue(ItemStoragePanel.showsItem(weapon, false, false, noHullChips, weaponsChosen));
        assertFalse(ItemStoragePanel.showsItem(weapon, false, false, EnumSet.of(HullItemType.BRIDGE), Set.of()));
        assertTrue(ItemStoragePanel.showsItem(weapon, false, false, EnumSet.of(HullItemType.BRIDGE), weaponsChosen));
    }

    @Test
    void theSkillTreeStorageAndSectionPickersNeverShowWeapons() {
        assertFalse(ItemStoragePanel.showsItem(weapon, true, false, Set.of(), Set.of()));
        assertFalse(ItemStoragePanel.showsItem(weapon, false, true, Set.of(), EnumSet.of(ItemType.WEAPON)));
    }

    @Test
    void choosingAnItemTypeLeavesTheDefaultFilterUntilReset() {
        ItemStorageFilter filter = new ItemStorageFilter();

        filter.toggleItemType(ItemType.WEAPON);
        assertFalse(filter.isDefault(false));

        filter.reset();
        assertTrue(filter.isDefault(false));
    }
}
