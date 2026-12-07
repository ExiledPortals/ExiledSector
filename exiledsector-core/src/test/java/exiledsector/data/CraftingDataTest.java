package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.items.crafting.InfusedCraft;
import exiledsector.items.crafting.InfusedCraftCosts;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.loot.BattleLootRates;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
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

    private static final String THREAT = "exiledSector_threat_feedstock";
    private static final String SHROUD = "exiledSector_shroud_feedstock";
    private static final String PHASE = "exiledSector_phase_feedstock";
    private static final Set<String> CHILD_TAGS_WITH_THEIR_OWN_CRAFTS = Set.of("ballistic", "non_beam_energy", "beam", "missile", "range",
            "rate_of_fire", "ammo");
    private static final Set<String> ROOT_TAGS_WITHOUT_CRAFTS = Set.of("weapon", "repair", "d_mods", "fleet", "conditional",
            "damage_type", "combat_readiness");
    private static final Set<String> THREAT_TAGS = Set.of("ballistic", "non_beam_energy", "beam", "missile", "strikecraft");
    private static final Set<String> SHROUD_TAGS = Set.of("defence", "range", "ammo", "logistics");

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

    @Test
    void theOfferedParentAndWeaponTagsOfferTheTaggedReforgeAndTheExchange() throws Exception {
        loadInfusedCraftCosts();
        List<String> offeredTags = ThemeTags.ids().stream()
                .filter(tag -> ThemeTags.allows(tag, ThemeTagScope.SHIP))
                .filter(tag -> ThemeTags.parent(tag) == null ? !ROOT_TAGS_WITHOUT_CRAFTS.contains(tag) : CHILD_TAGS_WITH_THEIR_OWN_CRAFTS.contains(tag))
                .toList();
        List<String> violations = new ArrayList<>();
        for (InfusedCraft craft : List.of(InfusedCraft.REFORGE_WITH_TAG, InfusedCraft.ADD_AND_REMOVE)) {
            if (!offeredTags.equals(craft.tags())) {
                violations.add(craft.id() + " offers " + craft.tags() + ", designed " + offeredTags);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyOfferedTagUsesTheFeedstockOfItsFamily() throws Exception {
        loadInfusedCraftCosts();
        List<String> violations = new ArrayList<>();
        for (String tag : InfusedCraft.REFORGE_WITH_TAG.tags()) {
            List<String> feedstocks = InfusedCraft.REFORGE_WITH_TAG.cost(tag).feedstockIds();
            if (!expectedFeedstocks(tag).equals(feedstocks)) {
                violations.add(tag + " uses " + feedstocks + ", expected " + expectedFeedstocks(tag));
            }
        }

        assertEquals(List.of(), violations);
    }

    private static void loadInfusedCraftCosts() throws Exception {
        TestCsv.load("tag", InfusedCraftCosts.dataPath(), ProjectFiles.csvRows(InfusedCraftCosts.dataPath()), InfusedCraftCosts::load);
    }

    private static List<String> expectedFeedstocks(String tag) {
        if ("affinity".equals(tag)) {
            return List.of(THREAT, SHROUD, PHASE);
        }
        if (THREAT_TAGS.contains(tag)) {
            return List.of(THREAT);
        }
        return List.of(SHROUD_TAGS.contains(tag) ? SHROUD : PHASE);
    }
}
