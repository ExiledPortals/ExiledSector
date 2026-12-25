package exiledsector.items.crafting;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTypes;
import exiledsector.items.UseVerdict;
import exiledsector.items.modifier.ModifierSlot;

import java.util.Set;
import java.util.function.Predicate;

public final class HullItemCraftRefusals {

    public static final String PREFIX = "ui.infusedCraft.refused.";

    private HullItemCraftRefusals() {
    }

    public static UseVerdict ofItem(Item item) {
        return ofItem(item, ItemDefinition::isSectionItem);
    }

    public static UseVerdict ofInfusedItem(Item item) {
        return ofItem(item, ItemTypes::takesInfusedCrafting);
    }

    private static UseVerdict ofItem(Item item, Predicate<ItemDefinition> takesCraft) {
        if (item == null) {
            return UseVerdict.refused(PREFIX + "loadFirst");
        }
        ItemDefinition definition = item.definition();
        if (definition == null || !takesCraft.test(definition) || !ItemTypes.takesCraftingItem(definition)) {
            return UseVerdict.refused(PREFIX + "itemType");
        }
        if (item.mirrored()) {
            return UseVerdict.refused(PREFIX + "mirrored");
        }
        if (item.corrupted()) {
            return UseVerdict.refused(PREFIX + "corrupted");
        }
        if (ItemCrafting.isLockedFromCraftingItem(definition)) {
            return UseVerdict.refused(PREFIX + "locked");
        }
        return UseVerdict.ALLOW;
    }

    public static UseVerdict ofInhibitors(Predicate<Set<ModifierSlot>> possibleWithInhibited, Set<ModifierSlot> inhibited, String impossibleKey) {
        if (possibleWithInhibited.test(inhibited)) {
            return UseVerdict.ALLOW;
        }
        return possibleWithInhibited.test(Set.of()) ? UseVerdict.refused(PREFIX + "inhibited") : UseVerdict.refused(impossibleKey);
    }
}
