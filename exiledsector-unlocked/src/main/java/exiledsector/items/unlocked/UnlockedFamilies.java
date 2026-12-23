package exiledsector.items.unlocked;

import exiledsector.items.Item;
import exiledsector.items.ItemType;
import exiledsector.items.lpc.UnlockedLpcFitting;
import exiledsector.items.lpc.UnlockedLpcs;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeapons;

import java.util.ArrayList;
import java.util.List;

public final class UnlockedFamilies {

    private static final List<UnlockedFamily> FAMILIES = List.of(
            new UnlockedFamily(UnlockedWeapons.CATALOGUE, UnlockedWeaponFitting.INSTANCE, UnlockedWeapons.SUPPORT, UnlockedWeapons.DATA_RULES,
                    UnlockedWeapons.CODEX_PAGE, UnlockedWeapons.EFFECTS, UnlockedWeapons::loadItems),
            new UnlockedFamily(UnlockedLpcs.CATALOGUE, UnlockedLpcFitting.INSTANCE, UnlockedLpcs.SUPPORT, UnlockedLpcs.DATA_RULES,
                    UnlockedLpcs.CODEX_PAGE, UnlockedLpcs.EFFECTS, UnlockedLpcs::loadItems));
    private static final List<PrivateFitting<?>> FITTINGS = FAMILIES.stream().<PrivateFitting<?>>map(UnlockedFamily::fitting).toList();

    private UnlockedFamilies() {
    }

    public static List<UnlockedFamily> all() {
        return FAMILIES;
    }

    public static List<PrivateFitting<?>> fittings() {
        return FITTINGS;
    }

    public static UnlockedCatalogue catalogueOf(ItemType itemType) {
        for (UnlockedFamily family : FAMILIES) {
            if (family.catalogue().itemType() == itemType) {
                return family.catalogue();
            }
        }
        return null;
    }

    public static List<UnlockedItem> items(List<Item> items) {
        List<UnlockedItem> unlocked = new ArrayList<>();
        for (Item item : items) {
            if (item instanceof UnlockedItem unlockedItem) {
                unlocked.add(unlockedItem);
            }
        }
        return unlocked;
    }

    public static void rebuildAll(List<Item> items) {
        for (PrivateFitting<?> fitting : FITTINGS) {
            fitting.specs().rebuildAll(items);
        }
    }
}
