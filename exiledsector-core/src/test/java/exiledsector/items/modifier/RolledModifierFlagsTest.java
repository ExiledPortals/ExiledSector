package exiledsector.items.modifier;

import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RolledModifierFlagsTest {

    private static final RolledLine LINE = new RolledLine("HULL_MULT", 5f);

    private static RolledModifier flagged(ModifierFlags flags) {
        return new RolledModifier("HULL_MULT", ModifierSlot.SUFFIX, List.of(LINE), flags);
    }

    @Test
    void effectNamesGatherEveryLineAcrossModifiersAndAnyMatchSharesAnEffect() {
        RolledModifier hybrid = new RolledModifier("plated_frame", ModifierSlot.PREFIX,
                List.of(new RolledLine("ARMOR_PERCENT", 6f), new RolledLine("HULL_PERCENT", 4f)));

        assertEquals(List.of("ARMOR_PERCENT", "HULL_PERCENT"), List.copyOf(hybrid.effectNames()));
        assertEquals(List.of("HULL_MULT", "ARMOR_PERCENT", "HULL_PERCENT"), List.copyOf(RolledModifier.effectNames(List.of(flagged(ModifierFlags.NONE), hybrid))));
        assertTrue(hybrid.sharesEffectWith(Set.of("HULL_PERCENT")));
        assertFalse(hybrid.sharesEffectWith(Set.of("HULL_MULT")));
    }

    @Test
    void eachFlagSetterChangesOnlyItsOwnFlag() {
        RolledModifier plain = flagged(ModifierFlags.NONE);

        assertEquals(new ModifierFlags(true, false, false, false), plain.asImmutable().flags());
        assertEquals(new ModifierFlags(false, true, false, false), plain.overchargedWith(List.of(LINE)).flags());
        assertEquals(new ModifierFlags(false, false, true, false), plain.asWarped().flags());
        assertEquals(new ModifierFlags(false, false, false, true), plain.asGrafted().flags());
        assertEquals(new ModifierFlags(true, true, true, true), plain.asImmutable().asWarped().asGrafted().overchargedWith(List.of(LINE)).flags());
    }

    @Test
    void copiesKeepEveryFlagAndRerollingDropsOnlyTheOvercharge() {
        ModifierFlags allFlags = new ModifierFlags(true, true, true, true);
        RolledModifier modifier = flagged(allFlags);

        assertEquals(allFlags, modifier.withModifierId("RENAMED").flags());
        assertEquals(allFlags, modifier.withLines(List.of(new RolledLine("HULL_MULT", 6f))).flags());
        assertEquals(allFlags, modifier.mapLines(line -> line).flags());
        assertEquals(new ModifierFlags(true, false, true, true), modifier.rerolled(effectName -> (ModifierLine) null, new Random(1L)).flags());
    }

    @Test
    void modifiersDifferingOnlyInFlagsAreNotEqual() {
        assertEquals(flagged(ModifierFlags.NONE.asWarped()), flagged(new ModifierFlags(false, false, true, false)));
        assertNotEquals(flagged(ModifierFlags.NONE), flagged(ModifierFlags.NONE.asImmutable()));
        assertNotEquals(flagged(ModifierFlags.NONE.asImmutable()), flagged(ModifierFlags.NONE.asOvercharged()));
        assertNotEquals(flagged(ModifierFlags.NONE), flagged(ModifierFlags.NONE.asGrafted()));
    }
}
