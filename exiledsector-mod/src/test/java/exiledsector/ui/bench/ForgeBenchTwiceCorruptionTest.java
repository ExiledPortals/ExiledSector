package exiledsector.ui.bench;

import exiledsector.charts.anomaly.forge.ChartForge;
import exiledsector.charts.anomaly.forge.ForgePrograms;
import exiledsector.charts.anomaly.forge.ForgeSite;
import exiledsector.charts.anomaly.forge.TestForgeRuns;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ForgeBenchTwiceCorruptionTest {

    private static final String RARE_BASE = "forge_rare_base_plate";
    private static final String UNIQUE_PLATE = "forge_unique_plate";
    private static final String RUN_ID = "forge_bench_run";
    private static final String TWICE_CORRUPT = "twice_corrupt";
    private static final long REPLACING_SEED = 2L;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aTwiceCorruptionThatReplacesTheItemHandsTheBenchTheReplacement() throws Exception {
        ItemDefinitions.register(List.of(TestItemDefinition.definition(RARE_BASE, HullItemType.ARMOR_PLATING)
                        .prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 1f, 100f, 1f), PoolEntry.of(ModifierSlot.PREFIX, "ARMOR_PERCENT", 1f, 100f, 1f))
                        .suffixes(PoolEntry.of(ModifierSlot.SUFFIX, "FLUX_CAPACITY_PERCENT", 1f, 100f, 1f),
                                PoolEntry.of(ModifierSlot.SUFFIX, "FLUX_DISSIPATION_PERCENT", 1f, 100f, 1f))
                        .build(),
                TestItemDefinition.definition(UNIQUE_PLATE, HullItemType.ARMOR_PLATING).unique().build()));
        ForgePrograms.register(new JSONArray().put(new JSONObject().put("id", TWICE_CORRUPT).put("item_types", "hull_item").put("feedstock", "10")
                .put("infused_feedstock_each", "0")));
        TestForgeRuns.liveDerelictForge(RUN_ID, List.of(ForgePrograms.byId(TWICE_CORRUPT)), 1);
        game.luna().set(CraftingMaterials.STORE_FIELD_ID, true);
        CraftingMaterials.forPlayer(game.cargo()).add(ItemDisassembly.FEEDSTOCK_ITEM_ID, 10);
        Item loaded = ItemStore.get().add(ItemData.rolled(ItemDefinitions.get(UNIQUE_PLATE), 1L, ItemRoll.withModifierCount(0)));
        loaded.corrupt(CorruptionOutcome.NOTHING);
        CraftingBenchPanel bench = mock(CraftingBenchPanel.class);
        when(bench.support()).thenReturn(ForgeCraftingBench.DERELICT_FORGE);
        when(bench.listener()).thenReturn(mock(CraftingBenchPanel.Listener.class));
        when(bench.loaded()).thenReturn(loaded);
        when(bench.craftingRandom()).thenReturn(new Random(REPLACING_SEED));

        new CraftingBenchOpenFlow(bench).confirmOpen(loaded, new ChartForge.Order(RUN_ID, ForgeSite.DERELICT_FORGE, ForgePrograms.byId(TWICE_CORRUPT)));

        ArgumentCaptor<Item> shown = ArgumentCaptor.forClass(Item.class);
        verify(bench).showOpenedItem(shown.capture());
        Item replacement = shown.getValue();
        assertNotSame(loaded, replacement);
        assertEquals(RARE_BASE, replacement.definitionId());
        assertSame(replacement, ItemStore.get().find(loaded.id()));
        assertTrue(replacement.twiceCorrupted());
    }
}
