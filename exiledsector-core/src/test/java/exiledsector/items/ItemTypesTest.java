package exiledsector.items;

import exiledsector.items.crafting.CorruptionOutcome;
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
        ItemTypeSupport registered = ItemTypes.of(ItemType.STAR_CHART);
        ItemTypes.unregister(ItemType.STAR_CHART);
        try {
            ItemTypeSupport support = ItemTypes.supportOf(ItemType.STAR_CHART);

            assertNull(ItemTypes.of(ItemType.STAR_CHART));
            assertSame(support, ItemTypes.supportOf(ItemType.STAR_CHART));
            assertSame(ItemType.STAR_CHART, support.type());
            assertFalse(support.available(null));
            assertTrue(ItemTypes.takesCraftingItem(ItemType.STAR_CHART));
            assertFalse(ItemTypes.tiered(ItemType.STAR_CHART));
            assertEquals(ItemTraits.LOWEST_TIER, ItemTypes.lowestTier(ItemType.STAR_CHART, "chart"));
            assertEquals(AffixLayout.DEFAULT_LIMITS, AffixLayout.limits(ItemType.STAR_CHART));
            assertEquals(AffixLayout.DEFAULT_LIMITS, AffixLayout.dropLimits(ItemType.STAR_CHART));
            assertInstanceOf(UnresolvedItem.class, support.create("item", "chart", 7L, List.of()));
        } finally {
            if (registered != null) {
                ItemTypes.register(registered);
            }
        }
    }

    @Test
    void anUntypedItemTakesNoCraftingItemAndFallsBackToTheInterfaceDefaults() {
        ItemTypeSupport untyped = ItemTypes.supportOf(null);

        assertNull(untyped.type());
        assertFalse(ItemTypes.takesCraftingItem(null));
        assertFalse(untyped.available(null));
        assertEquals(0, untyped.uniqueMinPlayerLevel());
        assertNull(untyped.cargoPrice(null, true));
        assertEquals(CorruptionOutcome.NANOSWARM_OUTCOMES, untyped.corruptionOdds(null).sharedOutcomes());
        assertEquals(CorruptionOutcome.TWICE_CORRUPTION_OUTCOMES, untyped.twiceCorruptionOdds(null).sharedOutcomes());
        assertEquals(1f, untyped.salvageShare());
        assertEquals(4, untyped.rolledTier("anything", 4));
        assertTrue(untyped.rollsAtTier("anything", 4));
    }
}
