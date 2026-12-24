package exiledsector.ui.socket;

import exiledsector.items.ItemType;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.crafting.material.Nanoswarm;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HullCraftingBenchCraftingItemsTest {

    private static CraftingMaterialFamily extra(String itemId, ItemType type) {
        CraftingMaterialFamily craftingItem = mock(CraftingMaterialFamily.class);
        when(craftingItem.itemId()).thenReturn(itemId);
        when(craftingItem.appliesTo(type)).thenReturn(true);
        when(craftingItem.appliesToShipItems()).thenCallRealMethod();
        return craftingItem;
    }

    @Test
    void anExtraHullItemCraftingItemShowsOnlyWhileOwned() {
        CraftingMaterialFamily engram = extra("engram", ItemType.HULL_ITEM);
        CraftingMaterialFamily chartOnly = extra("cipher", ItemType.STAR_CHART);
        List<CraftingMaterialFamily> registered = List.of(Nanoswarm.AUGMENTATION, engram, chartOnly);

        List<CraftingMaterialFamily> owned = HullCraftingBench.hullCraftingBenchCraftingItems(registered, itemId -> 1);
        List<CraftingMaterialFamily> none = HullCraftingBench.hullCraftingBenchCraftingItems(registered, itemId -> 0);

        assertEquals(Nanoswarm.values().length + 1, owned.size());
        assertTrue(owned.contains(engram));
        assertFalse(owned.contains(chartOnly));
        assertEquals(List.of(Nanoswarm.values()), none);
    }

    @Test
    void extraCraftingItemsLeaveTheOrbitForACentredColumn() {
        CraftingMaterialFamily engram = extra("engram", ItemType.HULL_ITEM);
        List<CraftingMaterialFamily> shown = HullCraftingBench.hullCraftingBenchCraftingItems(List.of(engram), itemId -> 1);

        assertEquals(List.of(Nanoswarm.values()), shown.stream().filter(HullCraftingBench.INSTANCE::inOrbit).toList());
        assertEquals(80f, CraftingBenchPanel.columnTileTop(0, 1, 100f, 40f, 10f, 300f));
        assertEquals(55f, CraftingBenchPanel.columnTileTop(0, 2, 100f, 40f, 10f, 300f));
        assertEquals(105f, CraftingBenchPanel.columnTileTop(1, 2, 100f, 40f, 10f, 300f));
        assertEquals(0f, CraftingBenchPanel.columnTileTop(0, 5, 60f, 40f, 10f, 300f), "a tall column stays inside the bench");
    }

    @Test
    void aBenchModeNoDomainServesFallsBackToTheHullCraftingBench() {
        assertEquals(HullCraftingBench.INSTANCE, BenchModes.of(BenchMode.HULL_ITEMS));
        assertEquals(HullCraftingBench.INSTANCE, BenchModes.of(new BenchMode("graphics/exiledSector/ui/bench_derelict_forge.png", 165f, 88f, 58f, 42f)));
        assertEquals(BenchMode.HULL_ITEMS, BenchModes.modeFor(ItemType.STAR_CHART));
    }
}
