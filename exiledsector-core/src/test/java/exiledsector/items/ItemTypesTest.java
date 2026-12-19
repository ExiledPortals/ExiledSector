package exiledsector.items;

import exiledsector.items.modifier.AffixLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTypesTest {

    @Test
    void aSwitchedOffTypeIsUnavailableButStillTakesCraftingItemsAndKeepsItsItemsUnresolved() {
        ItemTypeSupport support = ItemTypes.supportOf(ItemType.STAR_CHART);
        ItemDefinition chart = TestItemDefinition.definition("chart").type(ItemType.STAR_CHART).build();

        assertInstanceOf(UnregisteredItemType.class, support);
        assertSame(support, ItemTypes.supportOf(ItemType.STAR_CHART));
        assertSame(ItemType.STAR_CHART, support.type());
        assertFalse(support.available(null));
        assertTrue(ItemTypes.takesCraftingItem(chart));
        assertFalse(ItemTypes.tiered(chart));
        assertEquals(ItemTraits.LOWEST_TIER, ItemTypes.lowestTier(ItemType.STAR_CHART, "chart"));
        assertEquals(AffixLayout.DEFAULT_LIMITS, AffixLayout.limits(chart));
        assertEquals(AffixLayout.DEFAULT_LIMITS, AffixLayout.dropLimits(chart));
        assertInstanceOf(UnresolvedItem.class, support.create("item", "chart", 7L, List.of()));
    }

    @Test
    void anUntypedItemTakesNoCraftingItemAndIsNeverAvailable() {
        ItemTypeSupport untyped = ItemTypes.supportOf((ItemDefinition) null);

        assertNull(untyped.type());
        assertFalse(ItemTypes.takesCraftingItem(null));
        assertFalse(untyped.available(null));
    }
}
