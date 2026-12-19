package exiledsector.loot;

import exiledsector.items.HullItemType;
import exiledsector.items.ItemDefinition;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.crafting.material.CraftingInhibitor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DropTypeTest {

    @Test
    void everyDropTypeAddsUpThroughItsParentsToTheItemRoot() {
        for (DropType type : DropType.values()) {
            List<DropType> chain = type.chain();
            assertEquals(type, chain.get(0), type.name());
            assertEquals(DropType.ITEM, chain.get(chain.size() - 1), type.name());
            if (type == DropType.ITEM) {
                assertNull(type.parent());
            } else {
                List<DropType> expectedChain = new ArrayList<>(List.of(type));
                expectedChain.addAll(type.parent().chain());
                assertEquals(expectedChain, chain, type.name());
            }
        }
    }

    @Test
    void theNineSectionsSitUnderHullItemsAndEveryItemKindHasItsOwnNode() {
        for (HullItemType kind : HullItemType.values()) {
            DropType type = DropType.forHullItemType(kind);
            assertTrue(type.dropsHullItems());
            assertEquals(kind.isSection(), type.isSection(), kind.name());
            assertEquals(kind.isSection() ? DropType.HULL_ITEM : DropType.ITEM, type.parent(), kind.name());
        }
        assertNull(DropType.forHullItemType(null));
    }

    @Test
    void inhibitorsHaveTheirOwnCraftingNodeAndEveryOtherCraftingItemIsBasic() {
        for (CraftingInhibitor inhibitor : CraftingInhibitor.values()) {
            assertEquals(DropType.INHIBITOR, DropType.forCraftingItem(inhibitor.itemId()), inhibitor.name());
        }
        assertEquals(DropType.BASIC_CRAFTING_ITEM, DropType.forCraftingItem("exiledSector_augmentation_nanoswarm"));
        assertEquals(DropType.BASIC_CRAFTING_ITEM, DropType.forCraftingItem("exiledSector_replicator_nanoseed"));
        assertEquals(DropType.BASIC_CRAFTING_ITEM, DropType.forCraftingItem("exiledSector_reforge_cipher"));
    }

    @Test
    void aDefinitionReadsItsKindsNodeOrTheHullItemNodeOrTheRoot() {
        assertEquals(DropType.BRIDGE, DropType.forDefinition(definition(HullItemType.BRIDGE)));
        assertEquals(DropType.SUBROUTINE, DropType.forDefinition(definition(HullItemType.SUBROUTINE)));
    }

    private static ItemDefinition definition(HullItemType kind) {
        return TestItemDefinition.definition("test_" + kind.name(), kind).build();
    }

    @Test
    void withoutASectorEveryDropTypeCanDrop() {
        for (DropType type : DropType.values()) {
            assertTrue(type.canDrop(null), type.name());
        }
    }
}
