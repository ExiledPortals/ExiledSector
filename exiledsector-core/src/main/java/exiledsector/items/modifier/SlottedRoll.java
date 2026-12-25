package exiledsector.items.modifier;


public record SlottedRoll(ModifierSlot slot, RolledLine roll, ModifierLine line) {

    public ModifierCategory category() {
        return slot.category();
    }
}
