package exiledsector.ui.socket;

import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;

import java.util.EnumSet;
import java.util.Set;

public final class ItemStorageFilter {

    public enum Status {FREE, INSTALLED}

    public enum Sort {NEWEST, OLDEST, RAREST}

    static final ItemStorageFilter SESSION = new ItemStorageFilter();

    final Set<Status> statuses = EnumSet.of(Status.FREE);
    String query = "";
    Sort sort = Sort.NEWEST;
    final Set<ItemRarity> rarities = EnumSet.noneOf(ItemRarity.class);
    final Set<HullItemType> hullItemTypes = EnumSet.noneOf(HullItemType.class);
    final Set<ItemType> itemTypes = EnumSet.noneOf(ItemType.class);
    final ModifierSearch modifierSearch = new ModifierSearch();

    void toggleStatus(Status status) {
        toggle(statuses, status);
    }

    void setSort(Sort chosen) {
        sort = chosen;
    }

    void toggleRarity(ItemRarity rarity) {
        toggle(rarities, rarity);
    }

    void toggleHullItemType(HullItemType hullItemType) {
        toggle(hullItemTypes, hullItemType);
    }

    void toggleItemType(ItemType itemType) {
        toggle(itemTypes, itemType);
    }

    void setQuery(String value) {
        query = value == null ? "" : value;
    }

    boolean isDefault(boolean withModifierSearch) {
        return statuses.equals(EnumSet.of(Status.FREE)) && query.isBlank() && sort == Sort.NEWEST && rarities.isEmpty() && hullItemTypes.isEmpty()
                && itemTypes.isEmpty() && (!withModifierSearch || modifierSearch.isDefault());
    }

    void reset() {
        statuses.clear();
        statuses.add(Status.FREE);
        query = "";
        sort = Sort.NEWEST;
        rarities.clear();
        hullItemTypes.clear();
        itemTypes.clear();
        modifierSearch.clear();
    }

    private static <T> void toggle(Set<T> chosen, T value) {
        if (!chosen.remove(value)) {
            chosen.add(value);
        }
    }
}
