package exiledsector.ui.socket;

import exiledsector.items.HullItemType;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ItemStorageFilter {

    public enum Status {FREE, INSTALLED}

    public enum Sort {NEWEST, OLDEST, RAREST}

    static final List<ItemType> SOCKET_ITEM_TYPES = List.of(ItemType.HULL_ITEM, ItemType.WORMHOLE_ANCHOR);
    static final List<HullItemType> SOCKET_HULL_ITEM_TYPES = List.of(HullItemType.values());

    static final ItemStorageFilter SESSION = new ItemStorageFilter();

    final Set<Status> statuses = EnumSet.of(Status.FREE);
    String query = "";
    Sort sort = Sort.NEWEST;
    final Set<ItemRarity> rarities = EnumSet.noneOf(ItemRarity.class);
    final Set<HullItemType> sectionKinds = EnumSet.noneOf(HullItemType.class);
    final Set<HullItemType> socketHullItemTypes = EnumSet.allOf(HullItemType.class);
    boolean socketAnchorsChosen;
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

    void toggleSection(HullItemType sectionKind) {
        toggle(sectionKinds, sectionKind);
    }

    void toggleSocketHullItemType(HullItemType hullItemType) {
        toggle(socketHullItemTypes, hullItemType);
    }

    void toggleSocketAnchors() {
        socketAnchorsChosen = !socketAnchorsChosen;
    }

    boolean showsSocketItem(ItemType itemType, HullItemType hullItemType) {
        if (socketHullItemTypes.isEmpty() && !socketAnchorsChosen) {
            return true;
        }
        return switch (itemType) {
            case WORMHOLE_ANCHOR -> socketAnchorsChosen;
            case HULL_ITEM -> socketHullItemTypes.contains(hullItemType);
            default -> true;
        };
    }

    private boolean socketTypesAtDefault() {
        return socketHullItemTypes.size() == SOCKET_HULL_ITEM_TYPES.size() && !socketAnchorsChosen;
    }

    void setQuery(String value) {
        query = value == null ? "" : value;
    }

    boolean isDefault(boolean withModifierSearch, boolean withSocketItemTypes) {
        return statuses.equals(EnumSet.of(Status.FREE)) && query.isBlank() && sort == Sort.NEWEST && rarities.isEmpty() && sectionKinds.isEmpty()
                && (!withSocketItemTypes || socketTypesAtDefault()) && (!withModifierSearch || modifierSearch.isDefault());
    }

    void reset() {
        statuses.clear();
        statuses.add(Status.FREE);
        query = "";
        sort = Sort.NEWEST;
        rarities.clear();
        sectionKinds.clear();
        socketHullItemTypes.addAll(SOCKET_HULL_ITEM_TYPES);
        socketAnchorsChosen = false;
        modifierSearch.clear();
    }

    private static <T> void toggle(Set<T> chosen, T value) {
        if (!chosen.remove(value)) {
            chosen.add(value);
        }
    }
}
