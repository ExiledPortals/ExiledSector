package exiledsector.ui.socket;

import exiledsector.items.ItemStatTotals;
import exiledsector.items.modifier.ItemRarity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemStorageQueryTest {

    private static ItemStorageRow row(int order, String name, ItemRarity rarity, String installedIn, String... effectLines) {
        List<String> searchLines = new ArrayList<>();
        searchLines.add(name.toLowerCase(Locale.ROOT));
        for (String effectLine : effectLines) {
            searchLines.add(effectLine.toLowerCase(Locale.ROOT));
        }
        return new ItemStorageRow(null, order, rarity, searchLines, installedIn, ItemStatTotals.NONE, 1);
    }

    private static final ItemStorageRow MILITARY = row(0, "Military-grade Domain Subroutine", ItemRarity.COMMON, null,
            "Reduces shield upkeep by 25%.", "Increases beam weapon damage by 12%.");
    private static final ItemStorageRow CONSUMER = row(1, "Consumer-grade Domain Subroutine", ItemRarity.RARE, "ISS Ravenous",
            "Increases top speed by 7%.", "Increases ballistic weapon damage by 8%.");
    private static final ItemStorageRow CORE = row(2, "Remnant Fragment", ItemRarity.UNIQUE, null,
            "Increases flux capacity by 5%.", "Reduces shield upkeep by 10%.");
    private static final List<ItemStorageRow> ROWS = List.of(MILITARY, CONSUMER, CORE);

    private static List<ItemStorageRow> shown(ItemStorageFilter filter) {
        return ItemStorageQuery.apply(ROWS, filter, true);
    }

    private static ItemStorageFilter everything() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleStatus(ItemStorageFilter.Status.FREE);
        return filter;
    }

    @Test
    void anUntouchedFilterShowsOnlyFreeItemsNewestFirst() {
        assertEquals(List.of(CORE, MILITARY), shown(new ItemStorageFilter()));
        assertEquals(List.of(CORE, CONSUMER, MILITARY), shown(everything()));
    }

    @Test
    void statusSplitsFreeFromInstalledAndBothShowEverything() {
        ItemStorageFilter filter = new ItemStorageFilter();
        assertEquals(List.of(CORE, MILITARY), shown(filter));

        filter.toggleStatus(ItemStorageFilter.Status.FREE);
        filter.toggleStatus(ItemStorageFilter.Status.INSTALLED);
        assertEquals(List.of(CONSUMER), shown(filter));

        filter.toggleStatus(ItemStorageFilter.Status.FREE);
        assertEquals(List.of(CORE, CONSUMER, MILITARY), shown(filter));
    }

    @Test
    void rarityChipsShowAnyChosenRarityAndTogglingOneOffRemovesIt() {
        ItemStorageFilter filter = everything();
        filter.toggleRarity(ItemRarity.COMMON);
        assertEquals(List.of(MILITARY), shown(filter));

        filter.toggleRarity(ItemRarity.UNIQUE);
        assertEquals(List.of(CORE, MILITARY), shown(filter));

        filter.toggleRarity(ItemRarity.COMMON);
        filter.toggleRarity(ItemRarity.UNIQUE);
        assertEquals(List.of(CORE, CONSUMER, MILITARY), shown(filter));
    }

    @Test
    void searchFindsEffectsByTheirTextAndNeedsEveryWordOnOneLine() {
        ItemStorageFilter filter = everything();
        filter.setQuery("  Shield UPKEEP ");
        assertEquals(List.of(CORE, MILITARY), shown(filter));

        filter.setQuery("weapon damage");
        assertEquals(List.of(CONSUMER, MILITARY), shown(filter));

        filter.setQuery("shield damage");
        assertEquals(List.of(), shown(filter));

        filter.setQuery("remnant");
        assertEquals(List.of(CORE), shown(filter));
    }

    @Test
    void aNumberWithPlusKeepsOnlyLinesOfAtLeastThatValue() {
        ItemStorageFilter filter = everything();
        filter.setQuery("shield upkeep 20+");
        assertEquals(List.of(MILITARY), shown(filter));

        filter.setQuery("10+");
        assertEquals(List.of(CORE, MILITARY), shown(filter));

        filter.setQuery("speed 8+");
        assertEquals(List.of(), shown(filter));
    }

    @Test
    void rarestOrderPutsTheRarestFirst() {
        ItemStorageFilter filter = everything();
        filter.setSort(ItemStorageFilter.Sort.RAREST);
        assertEquals(List.of(CORE, CONSUMER, MILITARY), shown(filter));
    }

    @Test
    void oldestOrderListsTheFirstStoredItemFirst() {
        ItemStorageFilter filter = everything();
        filter.setSort(ItemStorageFilter.Sort.OLDEST);
        assertEquals(List.of(MILITARY, CONSUMER, CORE), shown(filter));
    }

    @Test
    void resetRestoresTheUntouchedFilter() {
        ItemStorageFilter filter = new ItemStorageFilter();
        filter.toggleStatus(ItemStorageFilter.Status.INSTALLED);
        filter.toggleRarity(ItemRarity.RARE);
        filter.setSort(ItemStorageFilter.Sort.OLDEST);
        filter.setQuery("speed");
        assertFalse(filter.isDefault(true, true));

        filter.reset();
        assertTrue(filter.isDefault(true, true));
        assertEquals(List.of(CORE, MILITARY), shown(filter));
    }

    private static final ItemStorageRow HARDENED = row(10, "Hardened Shield Emitter", ItemRarity.RARE, null,
            "10% less damage taken by shields.", "Increases flux dissipation by 3%.");
    private static final ItemStorageRow DISPERSION = row(11, "Dispersion Shield Emitter", ItemRarity.RARE, null,
            "8% less energy damage taken.", "Increases flux dissipation by 10%.");
    private static final ItemStorageRow BULWARK = row(12, "Bulwark Shield Emitter", ItemRarity.RARE, null,
            "5% less damage taken by shields.", "Increases flux dissipation by 9%.");
    private static final List<ItemStorageRow> EMITTERS = List.of(HARDENED, DISPERSION, BULWARK);

    private static List<ItemStorageRow> shownEmitters(String query) {
        ItemStorageFilter filter = everything();
        filter.setQuery(query);
        return ItemStorageQuery.apply(EMITTERS, filter, true);
    }

    @Test
    void quotedWordsMatchOnlyAsOnePhrase() {
        assertEquals(List.of(BULWARK, DISPERSION, HARDENED), shownEmitters("less damage"));
        assertEquals(List.of(BULWARK, HARDENED), shownEmitters("\"less damage\""));
        assertEquals(List.of(BULWARK, HARDENED), shownEmitters("\"less  damage"));
        assertEquals(List.of(BULWARK, HARDENED), shownEmitters("“less damage”"));
    }

    @Test
    void commaSeparatedTermsMustEachMatchSomeLine() {
        assertEquals(List.of(BULWARK, HARDENED), shownEmitters("\"less damage\", dissipation"));
        assertEquals(List.of(DISPERSION), shownEmitters("energy，dissipation 10+"));
        assertEquals(List.of(), shownEmitters("\"less damage\", speed"));
    }

    @Test
    void theLineValueIsItsFirstStandaloneNumber() {
        assertEquals(OptionalDouble.of(25), ItemStorageSearch.firstNumber("reduces shield upkeep by 25%."));
        assertEquals(OptionalDouble.of(1.5), ItemStorageSearch.firstNumber("multiplies range by 1.5x, then 3 more"));
        assertEquals(OptionalDouble.of(-10), ItemStorageSearch.firstNumber("-10% hull"));
        assertEquals(OptionalDouble.of(1200), ItemStorageSearch.firstNumber("adds 1,200 armor"));
        assertEquals(OptionalDouble.of(5), ItemStorageSearch.firstNumber("tier-3 core adds 5"));
        assertEquals(OptionalDouble.empty(), ItemStorageSearch.firstNumber("no numbers here"));
    }
}
