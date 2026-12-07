package exiledsector.ui.cargo;

import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.items.ItemData;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.schematic.RefitSchematic;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LootAlertTest {

    static Stream<Arguments> itemAlerts() {
        return Stream.of(
                Arguments.of("tuning", Nanoswarm.TUNING.itemId(), LootAlert.VALUABLE),
                Arguments.of("annulment", Nanoswarm.ANNULMENT.itemId(), LootAlert.VALUABLE),
                Arguments.of("immutable", Nanoswarm.IMMUTABLE.itemId(), LootAlert.VALUABLE),
                Arguments.of("replication", Nanoswarm.REPLICATION.itemId(), LootAlert.VALUABLE),
                Arguments.of("augmentation", Nanoswarm.AUGMENTATION.itemId(), LootAlert.STANDARD),
                Arguments.of("metamorph", Nanoswarm.METAMORPH.itemId(), LootAlert.STANDARD),
                Arguments.of("an inhibitor", CraftingInhibitor.PREFIX.itemId(), LootAlert.STANDARD),
                Arguments.of("a star chart", ItemData.STAR_CHART_ITEM_ID, LootAlert.STAR_CHART),
                Arguments.of("feedstock", ItemDisassembly.FEEDSTOCK_ITEM_ID, null),
                Arguments.of("a foreign item", "pristine_nanoforge", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("itemAlerts")
    void eachItemGetsItsAlert(String item, String itemId, LootAlert expected) {
        assertEquals(expected, LootAlert.of(new SpecialItemData(itemId, null)));
    }

    @Test
    void everyRefitSchematicTierHasItsOwnAlert() {
        for (RefitSchematic schematic : RefitSchematic.values()) {
            assertEquals(LootAlert.REFIT_SCHEMATIC, LootAlert.of(schematic.toSpecialItem()));
        }
    }

    @Test
    void itemRarityPicksTheAlert() {
        assertNull(LootAlert.of(ItemRarity.COMMON));
        assertEquals(LootAlert.STANDARD, LootAlert.of(ItemRarity.RARE));
        assertEquals(LootAlert.VALUABLE, LootAlert.of(ItemRarity.UNIQUE));
    }
}
