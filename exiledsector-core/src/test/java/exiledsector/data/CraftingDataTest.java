package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.loot.BattleLootRates;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(ThemeTagsExtension.class)
class CraftingDataTest {

    @Test
    void theBattleLootTableHasCraftingItemAndFeedstockRowsAndNoPerItemCraftingRows() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(BattleLootRates.DATA_PATH);
        Set<String> drops = new HashSet<>();
        for (int index = 0; index < rows.length(); index++) {
            drops.add(rows.getJSONObject(index).optString("drop").trim());
        }
        List<String> violations = new ArrayList<>();
        for (String rate : List.of(BattleLootRates.CRAFTING_ITEM_RATE, BattleLootRates.FEEDSTOCK_RATE)) {
            if (!drops.contains(rate)) {
                violations.add("no " + rate + " row");
            }
        }
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            if (drops.contains(nanoswarm.itemId())) {
                violations.add("per-item row " + nanoswarm.itemId());
            }
        }
        for (CraftingInhibitor inhibitor : CraftingInhibitor.values()) {
            if (drops.contains(inhibitor.itemId())) {
                violations.add("per-item row " + inhibitor.itemId());
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyCoreCraftingItemDropsAndOnlyTagInhibitorsAreChartOnly() throws Exception {
        TestCsv.load("item", CraftingDrops.DATA_PATH, ProjectFiles.csvRows(CraftingDrops.DATA_PATH), CraftingDrops::load);
        List<String> violations = new ArrayList<>();
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            if (CraftingDrops.weight(nanoswarm.itemId()) <= 0f) {
                violations.add(nanoswarm.itemId() + " never drops");
            }
            if (CraftingDrops.chartOnly(nanoswarm.itemId())) {
                violations.add(nanoswarm.itemId() + " drops only in charts");
            }
        }
        for (CraftingInhibitor inhibitor : CraftingInhibitor.values()) {
            boolean tagInhibitor = CraftingInhibitor.inhibitedSlots(List.of(inhibitor)).isEmpty();
            if (CraftingDrops.weight(inhibitor.itemId()) <= 0f) {
                violations.add(inhibitor.itemId() + " never drops");
            }
            if (CraftingDrops.chartOnly(inhibitor.itemId()) != tagInhibitor) {
                violations.add(inhibitor.itemId() + (tagInhibitor ? " is a tag inhibitor that drops outside charts" : " drops only in charts"));
            }
        }

        assertEquals(List.of(), violations);
    }
}
