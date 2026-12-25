package exiledsector.items.name;

import exiledsector.items.ItemDefinition;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierSlot;

public final class TestItemNames {

    private TestItemNames() {
    }

    public static boolean hasName(ItemDefinition definition, String modifierId, ModifierSlot slot) {
        PoolEntry entry = definition.poolEntryFor(modifierId, slot);
        if (entry != null && ItemModifiers.hasName(entry.modifier().id())) {
            return true;
        }
        Modifier listed = ItemModifiers.get(modifierId);
        if (listed != null && listed.slot() == slot && ItemModifiers.hasName(listed.id())) {
            return true;
        }
        return ItemModifiers.namedForEffect(modifierId, slot) != null;
    }
}
