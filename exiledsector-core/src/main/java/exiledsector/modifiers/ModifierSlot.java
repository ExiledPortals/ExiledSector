package exiledsector.modifiers;

import exiledsector.data.EnumKeys;

public enum ModifierSlot {
    IMPLICIT(ModifierCategory.IMPLICIT),
    PREFIX(ModifierCategory.EXPLICIT),
    SUFFIX(ModifierCategory.EXPLICIT);

    private final ModifierCategory category;

    ModifierSlot(ModifierCategory category) {
        this.category = category;
    }

    public ModifierCategory category() {
        return category;
    }

    public boolean isExplicit() {
        return category == ModifierCategory.EXPLICIT;
    }

    public String id() {
        return EnumKeys.key(this);
    }

    public static ModifierSlot byIdOrNull(String id) {
        return EnumKeys.byId(values(), ModifierSlot::id, id);
    }
}
