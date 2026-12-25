package exiledsector.items.crafting;

import exiledsector.items.Item;

public record ForgeResult(Item item, CorruptionOutcome twiceCorruption) {

    public static ForgeResult ranOn(Item item, boolean ran) {
        return ran ? new ForgeResult(item, null) : null;
    }

    public boolean destroyed() {
        return twiceCorruption == CorruptionOutcome.DESTROYED;
    }
}
