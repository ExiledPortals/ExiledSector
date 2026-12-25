package exiledsector.ui.chart;

import exiledsector.charts.anomaly.forge.ForgePrograms;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ForgeOperation;
import exiledsector.items.crafting.ForgeResult;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ForgeCraftingBenchTest {

    private static final String PLATE = "forge_message_plate";
    private static final ForgePrograms.Program TWICE_CORRUPT = new ForgePrograms.Program("twice_corrupt", ForgeOperation.TWICE_CORRUPT, Set.of(), 10, 0);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();

    @BeforeEach
    void registerPlate() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition(PLATE, HullItemType.ARMOR_PLATING)
                .prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 1f, 100f, 1f), PoolEntry.of(ModifierSlot.PREFIX, "ARMOR_PERCENT", 1f, 100f, 1f))
                .suffixes(PoolEntry.of(ModifierSlot.SUFFIX, "FLUX_CAPACITY_PERCENT", 1f, 100f, 1f), PoolEntry.of(ModifierSlot.SUFFIX, "FLUX_DISSIPATION_PERCENT", 1f, 100f, 1f))
                .build()));
    }

    private Item plateWith(int modifierCount) {
        return store.add(ItemData.rolled(ItemDefinitions.get(PLATE), 1L, ItemRoll.withModifierCount(modifierCount)));
    }

    @Test
    void becomingRareNamesTheRarityTheItemCameOutWith() {
        Item common = plateWith(2);
        Item rare = plateWith(3);
        assertEquals(ItemRarity.COMMON, common.rarity());
        assertEquals(ItemRarity.RARE, rare.rarity());

        assertEquals(ForgeCraftingBench.RAN_PREFIX + "twice_corrupt.became_common",
                ForgeCraftingBench.ranMessageKey(TWICE_CORRUPT, new ForgeResult(common, CorruptionOutcome.BECAME_RARE)));
        assertEquals(ForgeCraftingBench.RAN_PREFIX + "twice_corrupt.became_rare",
                ForgeCraftingBench.ranMessageKey(TWICE_CORRUPT, new ForgeResult(rare, CorruptionOutcome.BECAME_RARE)));
        assertEquals(ForgeCraftingBench.RAN_PREFIX + "twice_corrupt.values_randomised",
                ForgeCraftingBench.ranMessageKey(TWICE_CORRUPT, new ForgeResult(common, CorruptionOutcome.VALUES_RANDOMISED)));
    }
}
