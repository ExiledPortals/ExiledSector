package exiledsector.ui.socket;

import exiledsector.items.ItemKind;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ItemStorageFilter {

    public enum Status {FREE, INSTALLED}

    public enum Sort {NEWEST, OLDEST, RAREST}

    static final List<ItemType> SOCKET_ITEM_TYPES = List.of(ItemType.SUBROUTINE, ItemType.WORMHOLE_ANCHOR);
    private static final Set<ItemType> DEFAULT_SOCKET_ITEM_TYPES = EnumSet.of(ItemType.SUBROUTINE);

    static final ItemStorageFilter SESSION = new ItemStorageFilter();

    final Set<Status> statuses = EnumSet.of(Status.FREE);
    String query = "";
    Sort sort = Sort.NEWEST;
    final Set<ItemRarity> rarities = EnumSet.noneOf(ItemRarity.class);
    final Set<ItemKind> sectionKinds = EnumSet.noneOf(ItemKind.class);
    final Set<ItemType> socketItemTypes = EnumSet.copyOf(DEFAULT_SOCKET_ITEM_TYPES);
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

    void toggleSection(ItemKind sectionKind) {
        toggle(sectionKinds, sectionKind);
    }

    void toggleSocketItemType(ItemType socketItemType) {
        toggle(socketItemTypes, socketItemType);
    }

    boolean showsSocketItemType(ItemType itemType) {
        return socketItemTypes.isEmpty() || socketItemTypes.contains(itemType) || !SOCKET_ITEM_TYPES.contains(itemType);
    }

    void setQuery(String value) {
        query = value == null ? "" : value;
    }

    boolean isDefault() {
        return isDefault(true);
    }

    boolean isDefault(boolean withModifierSearch) {
        return isDefault(withModifierSearch, true);
    }

    boolean isDefault(boolean withModifierSearch, boolean withSocketItemTypes) {
        return statuses.equals(EnumSet.of(Status.FREE)) && query.isBlank() && sort == Sort.NEWEST && rarities.isEmpty() && sectionKinds.isEmpty()
                && (!withSocketItemTypes || socketItemTypes.equals(DEFAULT_SOCKET_ITEM_TYPES)) && (!withModifierSearch || modifierSearch.isDefault());
    }

    void reset() {
        statuses.clear();
        statuses.add(Status.FREE);
        query = "";
        sort = Sort.NEWEST;
        rarities.clear();
        sectionKinds.clear();
        socketItemTypes.clear();
        socketItemTypes.addAll(DEFAULT_SOCKET_ITEM_TYPES);
        modifierSearch.clear();
    }

    private static <T> void toggle(Set<T> chosen, T value) {
        if (!chosen.remove(value)) {
            chosen.add(value);
        }
    }
}
