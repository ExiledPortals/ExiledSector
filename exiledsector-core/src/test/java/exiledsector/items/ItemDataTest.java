package exiledsector.items;

import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.FrozenName;
import exiledsector.items.modifier.ModifierSlot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDataTest {

    @Test
    void withExplicitsReplacesTheModifiersAndNameButKeepsTheRest() {
        ItemTraits traits = ItemTraits.ofTier(3);
        ItemData item = new ItemData("some_plate", 42L, List.of(), FrozenName.NONE, traits);
        List<RolledModifier> replacementExplicits = List.of(RolledModifier.single(ModifierSlot.PREFIX, new RolledLine("HULL_MULT", 5f)));
        FrozenName replacementName = FrozenName.product("Sturdy", null, null, null);

        ItemData replaced = item.withExplicits(replacementExplicits, replacementName);

        assertEquals("some_plate", replaced.definitionId());
        assertEquals(42L, replaced.seed());
        assertEquals(replacementExplicits, replaced.explicits());
        assertSame(replacementName, replaced.frozenName());
        assertSame(traits, replaced.traits());
    }

    @Test
    void aDefinitionIsAHullItemOnlyWhenItFitsAHullSection() {
        ItemDefinition plate = TestItemDefinition.definition("plate", HullItemType.ARMOR_PLATING).build();
        ItemDefinition chart = TestItemDefinition.definition("chart").type(ItemType.STAR_CHART).build();

        assertTrue(plate.isSectionItem());
        assertFalse(chart.isSectionItem());
    }

    @Test
    void anItemWithNoKnownDefinitionIsNotAHullItem() {
        assertFalse(new ItemData("no_such_definition", 1L).isSectionItem());
    }
}
