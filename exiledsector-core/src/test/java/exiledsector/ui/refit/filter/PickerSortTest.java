package exiledsector.ui.refit.filter;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PickerSortTest {

    private final FilterState weapons = new FilterState(PickerType.WEAPONS);
    private final TestEntry gauss = TestEntry.named("Gauss Cannon").sortValue(SortKey.RANGE, 1200f);
    private final TestEntry needler = TestEntry.named("Light Needler").sortValue(SortKey.RANGE, 700f);
    private final TestEntry mauler = TestEntry.named("Heavy Mauler").sortValue(SortKey.RANGE, 1000f);
    private final Map<Object, TestEntry> entriesByRow = Map.of("gaussRow", gauss, "needlerRow", needler, "maulerRow", mauler);

    private List<Object> sorted(List<Object> rows, Set<Object> freeRows, SearchMode searchMode) {
        return PickerSort.sorted(rows, entriesByRow::get, freeRows::contains, weapons, searchMode);
    }

    @Test
    void vanillasOwnOrderStaysForOpHighestFirst() {
        List<Object> rows = List.of("needlerRow", "gaussRow", "maulerRow");

        assertEquals(rows, sorted(rows, Set.of(), SearchMode.SORT_AND_FILTER));
    }

    @Test
    void aSortKeyOrdersTheRows() {
        weapons.sortBy(SortKey.RANGE);

        assertEquals(List.of("gaussRow", "maulerRow", "needlerRow"),
                sorted(List.of("needlerRow", "gaussRow", "maulerRow"), Set.of(), SearchMode.SORT_AND_FILTER));
    }

    @Test
    void ownedWeaponsStayAheadOfOnesForSale() {
        weapons.sortBy(SortKey.RANGE);

        assertEquals(List.of("needlerRow", "gaussRow", "maulerRow"),
                sorted(List.of("gaussRow", "maulerRow", "needlerRow"), Set.of("needlerRow"), SearchMode.SORT_AND_FILTER));
    }

    @Test
    void namesSortAlphabeticallyFirst() {
        weapons.sortBy(SortKey.NAME);

        assertEquals(List.of("gaussRow", "maulerRow", "needlerRow"),
                sorted(List.of("needlerRow", "maulerRow", "gaussRow"), Set.of(), SearchMode.SORT_AND_FILTER));
    }

    @Test
    void theBestSearchMatchComesFirst() {
        weapons.search("needler");

        assertEquals(List.of("needlerRow", "gaussRow", "maulerRow"),
                sorted(List.of("gaussRow", "maulerRow", "needlerRow"), Set.of("gaussRow"), SearchMode.SORT));
    }

    @Test
    void rowsThatCannotBeInstalledStayLast() {
        TestEntry blocked = TestEntry.named("Blocked Lance").sortValue(SortKey.RANGE, 5000f).sortValue(SortKey.OP, PickerSort.UNINSTALLABLE_OP);
        Map<Object, TestEntry> withBlocked = Map.of("blockedRow", blocked, "needlerRow", needler);
        weapons.sortBy(SortKey.RANGE);

        assertEquals(List.of("needlerRow", "blockedRow"),
                PickerSort.sorted(List.of("blockedRow", "needlerRow"), withBlocked::get, row -> false, weapons, SearchMode.SORT_AND_FILTER));
    }

    @Test
    void rowsWithoutAnEntryGoLast() {
        weapons.sortBy(SortKey.RANGE);

        assertEquals(List.of("gaussRow", "needlerRow", "unknownRow"),
                sorted(List.of("unknownRow", "needlerRow", "gaussRow"), Set.of(), SearchMode.SORT_AND_FILTER));
    }
}
