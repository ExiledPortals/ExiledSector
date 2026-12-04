package exiledsector.ui.socket;

import exiledsector.i18n.RealCatalogue;
import exiledsector.items.Item;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftingBenchStringKeysTest {

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh_CN"})
    void everyKeyTheCraftingBenchBuildsForAKernelExists(String language) throws Exception {
        JSONObject catalogue = new JSONObject(RealCatalogue.entries(language));
        List<String> missing = new ArrayList<>();
        for (String itemId : MaterialItems.ids()) {
            require(catalogue, "material." + itemId + ".name", missing);
            require(catalogue, "material." + itemId + ".description", missing);
        }
        for (Nanoswarm craftingItem : Nanoswarm.values()) {
            require(catalogue, HullCraftingBench.INSTANCE.craftingItemDescriptionKey(craftingItem), missing);
        }
        for (CraftingInhibitor inhibitor : CraftingInhibitor.values()) {
            require(catalogue, InhibitorTrayEntry.descriptionKey(inhibitor), missing);
            require(catalogue, CraftingBenchPanel.inhibitorOnKey(inhibitor), missing);
        }
        require(catalogue, InhibitorTray.INSTANCE.titleKey(), missing);
        require(catalogue, InhibitorTray.INSTANCE.emptyKey(), missing);
        for (ModifierSlot slot : List.of(ModifierSlot.PREFIX, ModifierSlot.SUFFIX)) {
            require(catalogue, Item.captionSlotKey(slot), missing);
        }
        require(catalogue, "item.tooltip.captionLine", missing);
        assertEquals(List.of(), missing);
    }

    private static void require(JSONObject catalogue, String key, List<String> missing) {
        if (!catalogue.has(key)) {
            missing.add(key);
        }
    }
}
