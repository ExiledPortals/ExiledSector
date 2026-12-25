package exiledsector.items.crafting;

import exiledsector.items.Item;
import exiledsector.items.modifier.ModifierLine;

import java.util.Random;

public final class TestCorruption {

    private TestCorruption() {
    }

    public static Item randomiseValues(Item item, Random random) {
        return ItemCorruption.randomiseValues(item, random, ItemCorruption.CORRUPTION_RANGE_STRETCH);
    }

    public static ModifierLine stretchedForCorruption(ModifierLine lineDefinition) {
        return ItemCorruption.stretchedForCorruption(lineDefinition, ItemCorruption.CORRUPTION_RANGE_STRETCH);
    }
}
