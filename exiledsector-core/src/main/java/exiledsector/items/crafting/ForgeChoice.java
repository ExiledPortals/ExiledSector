package exiledsector.items.crafting;

import exiledsector.items.ItemKind;
import exiledsector.items.modifier.RolledModifier;

public record ForgeChoice(ItemKind itemType, RolledModifier modifier) {

    public static final ForgeChoice WHOLE_ITEM = new ForgeChoice(null, null);

    public static ForgeChoice itemType(ItemKind itemType) {
        return new ForgeChoice(itemType, null);
    }

    public static ForgeChoice modifier(RolledModifier modifier) {
        return new ForgeChoice(null, modifier);
    }
}
