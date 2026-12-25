package exiledsector.items;

import exiledsector.items.modifier.ModifierFlags;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class AddedFixedLinesTest {

    private static final Modifier PRISMATIC = new Modifier("prismatic", ModifierSlot.PREFIX, List.of(
            ModifierLine.range("BEAM_WEAPON_SPLIT_TARGETS_FLAT", 1f, 1f), ModifierLine.range("BEAM_WEAPON_INSTANT_TRAVEL", 1f, 1f)));
    private static final Modifier HARDENED = new Modifier("hardened", ModifierSlot.SUFFIX, List.of(
            ModifierLine.range("ARMOR_PERCENT", 10f, 20f), ModifierLine.range("HULL_PERCENT", 5f, 15f)));
    private static final RolledModifier OLD_PRISMATIC = new RolledModifier("prismatic", ModifierSlot.PREFIX,
            List.of(new RolledLine("BEAM_WEAPON_SPLIT_TARGETS_FLAT", 1f)));

    @BeforeEach
    void register() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition("suite", HullItemType.WEAPON_MOUNT).name("Suite")
                .prefixes(PRISMATIC).suffixes(HARDENED).build()));
    }

    @Test
    void anOwnedModifierGainsAFixedLineAddedToItsModifierAfterItWasRolled() {
        Item owned = Item.create("suite_1", "suite", 7L, List.of(OLD_PRISMATIC));

        assertEquals(List.of(new RolledLine("BEAM_WEAPON_SPLIT_TARGETS_FLAT", 1f), new RolledLine("BEAM_WEAPON_INSTANT_TRAVEL", 1f)),
                owned.explicits().get(0).lines());
    }

    @Test
    void aDecodedModifierGainsTheAddedFixedLineToo() {
        List<RolledModifier> decoded = ItemCodec.decodeModifiers(ItemCodec.modifiers(List.of(OLD_PRISMATIC)), "suite");

        assertEquals(List.of("BEAM_WEAPON_SPLIT_TARGETS_FLAT", "BEAM_WEAPON_INSTANT_TRAVEL"),
                decoded.get(0).lines().stream().map(RolledLine::effectName).toList());
    }

    @Test
    void aMissingLineThatCanVaryIsNotAdded() {
        RolledModifier oldHardened = new RolledModifier("hardened", ModifierSlot.SUFFIX, List.of(new RolledLine("ARMOR_PERCENT", 12f)));
        ItemDefinition definition = ItemDefinitions.get("suite");

        assertSame(oldHardened, definition.withAddedFixedLines(List.of(oldHardened)).get(0));
    }

    @Test
    void aWarpedModifierKeepsItsLines() {
        RolledModifier warped = new RolledModifier("prismatic", ModifierSlot.PREFIX, OLD_PRISMATIC.lines(),
                new ModifierFlags(false, false, true, false));
        ItemDefinition definition = ItemDefinitions.get("suite");

        assertSame(warped, definition.withAddedFixedLines(List.of(warped)).get(0));
    }
}
