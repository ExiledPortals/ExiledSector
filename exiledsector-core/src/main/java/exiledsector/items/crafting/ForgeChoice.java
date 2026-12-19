package exiledsector.items.crafting;

import exiledsector.items.HullItemType;
import exiledsector.items.modifier.RolledModifier;

public record ForgeChoice(HullItemType itemType, RolledModifier modifier) {

    public static final ForgeChoice WHOLE_ITEM = new ForgeChoice(null, null);

    public static ForgeChoice itemType(HullItemType itemType) {
        return new ForgeChoice(itemType, null);
    }

    public static ForgeChoice modifier(RolledModifier modifier) {
        return new ForgeChoice(null, modifier);
    }
}
