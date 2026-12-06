package exiledsector.ui.socket;

import exiledsector.charts.StarChartSettings;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.TestCraftingMaterials;
import exiledsector.items.crafting.material.Engram;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EngramTrayTest {

    private static final Engram REVENANT = engram("exiledSector_test_revenant");
    private static final Engram VIGIL = engram("exiledSector_test_vigil");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static Engram engram(String itemId) {
        return new Engram(itemId, itemId, "HULL_PERCENT", Set.of(ItemType.HULL_ITEM), 1, 1f, Color.WHITE);
    }

    @Test
    void theEngramTrayListsOnlyTheEngramsYouHoldAsCraftingItems() {
        CraftingMaterials materials = TestCraftingMaterials.stored(Map.of(VIGIL.itemId(), 3));
        BenchTrayContext context = mock(BenchTrayContext.class);
        when(context.materials()).thenReturn(materials);

        List<BenchTrayEntry> entries = EngramTray.held(List.of(REVENANT, VIGIL), materials);

        assertEquals(List.of(new CraftingItemTrayEntry(VIGIL)), entries);
        assertEquals("3", entries.get(0).badge(context));
    }

    @Test
    void theEngramTraySplitsHeldEngramsIntoAPrefixAndASuffixColumn() {
        CraftingMaterials materials = TestCraftingMaterials.stored(Map.of(VIGIL.itemId(), 3, REVENANT.itemId(), 1));
        BenchTrayEntry vigil = new CraftingItemTrayEntry(VIGIL);

        List<BenchTray.Column> columns = EngramTray.sided(List.of(REVENANT, VIGIL), materials, vigil::equals);

        assertEquals(List.of(EngramTray.PREFIXES_KEY, EngramTray.SUFFIXES_KEY), columns.stream().map(BenchTray.Column::headingKey).toList());
        assertEquals(List.of(vigil), columns.stream().flatMap(column -> column.entries().stream()).toList());
    }

    @Test
    void theInfusedTrayOrdersRowsByFeedstockCostThenByAction() {
        InfusedCraftingTray.CraftRow cheapExchange = row(100, InfusedCraftingTray.Action.EXCHANGE);
        InfusedCraftingTray.CraftRow cheapReforge = row(100, InfusedCraftingTray.Action.REFORGE);
        InfusedCraftingTray.CraftRow dearReforge = row(1000, InfusedCraftingTray.Action.REFORGE);
        InfusedCraftingTray.CraftRow cheapBiomeReforge = row(100, InfusedCraftingTray.Action.BIOME_REFORGE);
        List<InfusedCraftingTray.CraftRow> rows = new java.util.ArrayList<>(List.of(dearReforge, cheapExchange, cheapReforge, cheapBiomeReforge));

        rows.sort(InfusedCraftingTray.ROW_ORDER);

        assertEquals(List.of(cheapReforge, cheapBiomeReforge, cheapExchange, dearReforge), rows);
    }

    private static InfusedCraftingTray.CraftRow row(int feedstockAmount, InfusedCraftingTray.Action action) {
        InfusedCraftingTray.CraftRow row = mock(InfusedCraftingTray.CraftRow.class);
        when(row.feedstockAmount()).thenReturn(feedstockAmount);
        when(row.action()).thenReturn(action);
        return row;
    }

    @Test
    void theHullCraftingBenchOffersTheChartTraysOnlyWhileStarChartsAreOn() {
        assertEquals(List.of(InhibitorTray.INSTANCE, EngramTray.INSTANCE, InfusedCraftingTray.INSTANCE), HullCraftingBench.INSTANCE.trays());

        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();

        assertEquals(List.of(InhibitorTray.INSTANCE), HullCraftingBench.INSTANCE.trays());
    }
}
