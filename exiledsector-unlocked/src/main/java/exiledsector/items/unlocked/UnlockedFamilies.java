package exiledsector.items.unlocked;

import exiledsector.items.Item;
import exiledsector.items.lpc.UnlockedLpcFitting;
import exiledsector.items.weapon.UnlockedWeaponFitting;

import java.util.ArrayList;
import java.util.List;

public final class UnlockedFamilies {

    private static final List<PrivateFitting<?>> FITTINGS = List.of(UnlockedWeaponFitting.INSTANCE, UnlockedLpcFitting.INSTANCE);

    private UnlockedFamilies() {
    }

    public static List<PrivateFitting<?>> fittings() {
        return FITTINGS;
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
            fitting.family().rebuildAll(items);
        }
    }
}
