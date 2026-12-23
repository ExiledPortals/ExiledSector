package exiledsector.ui.refit.filter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

final class PickerSort {

    static final float UNINSTALLABLE_OP = 1000f;

    private record Keyed(Object item, PickerEntry entry, boolean uninstallable, boolean free, int searchScore) {
    }

    private PickerSort() {
    }

    static boolean keepsVanillaOrder(FilterState state, SearchMode searchMode) {
        return state.sortKey() == SortKey.OP && state.sortDescending() && !ranksBySearch(state, searchMode);
    }

    static List<Object> sorted(List<?> items, Function<Object, PickerEntry> entryOf, Predicate<Object> isFree, FilterState state,
                               SearchMode searchMode) {
        List<Object> ordered = new ArrayList<>(items);
        if (keepsVanillaOrder(state, searchMode)) {
            return ordered;
        }
        boolean rankBySearch = ranksBySearch(state, searchMode);
        String query = state.searchText().trim();
        List<Keyed> keyed = new ArrayList<>(items.size());
        for (Object item : items) {
            PickerEntry entry = entryOf.apply(item);
            int searchScore = rankBySearch && entry != null ? NameMatch.bestScore(query, entry.name(), entry.designNames()) : 0;
            boolean uninstallable = entry != null && entry.sortValue(SortKey.OP) >= UNINSTALLABLE_OP;
            keyed.add(new Keyed(item, entry, uninstallable, isFree.test(item), searchScore));
        }
        keyed.sort(order(state.sortKey(), state.sortDescending(), rankBySearch));
        ordered.clear();
        for (Keyed sortedItem : keyed) {
            ordered.add(sortedItem.item());
        }
        return ordered;
    }

    private static boolean ranksBySearch(FilterState state, SearchMode searchMode) {
        return searchMode.sorts() && !state.searchText().isBlank();
    }

    private static Comparator<Keyed> order(SortKey key, boolean descending, boolean rankBySearch) {
        Comparator<Keyed> order = Comparator.comparing((Keyed keyed) -> keyed.entry() == null);
        order = order.thenComparing(Keyed::uninstallable);
        if (rankBySearch) {
            order = order.thenComparing(Comparator.comparingInt(Keyed::searchScore).reversed());
        }
        order = order.thenComparing(keyed -> !keyed.free());
        if (key == SortKey.OP && descending) {
            return order;
        }
        return order.thenComparing(Keyed::entry, entryOrder(key, descending));
    }

    private static Comparator<PickerEntry> entryOrder(SortKey key, boolean descending) {
        Comparator<PickerEntry> ascending = key == SortKey.NAME
                ? Comparator.comparing(PickerEntry::name, String.CASE_INSENSITIVE_ORDER)
                : Comparator.comparingDouble(entry -> entry.sortValue(key));
        return Comparator.nullsLast(descending ? ascending.reversed() : ascending);
    }
}
