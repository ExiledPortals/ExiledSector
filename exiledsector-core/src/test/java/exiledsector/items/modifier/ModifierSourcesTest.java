package exiledsector.items.modifier;

import exiledsector.items.HullItemType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModifierSourcesTest {

    private static final String MODIFIER = "TIMEFLOW_PERCENT_TEST";
    private static final String OWNER = "biome:test";

    @Test
    void aReservationKeepsItsOwnerAndJoinsThePartsItsOwnerAdds() {
        ModifierSources.reserve(MODIFIER, OWNER, List.of(HullItemType.BRIDGE));
        ModifierSources.reserve(MODIFIER, OWNER, List.of(HullItemType.REACTOR));

        assertTrue(ModifierSources.isReserved(MODIFIER));
        assertEquals(OWNER, ModifierSources.owner(MODIFIER));
        assertEquals(Set.of(HullItemType.BRIDGE, HullItemType.REACTOR), ModifierSources.all().get(MODIFIER).parts());
    }

    @Test
    void anotherOwnerCannotReserveTheSameModifier() {
        ModifierSources.reserve(MODIFIER, OWNER, List.of(HullItemType.BRIDGE));

        assertThrows(IllegalArgumentException.class, () -> ModifierSources.reserve(MODIFIER, "biome:other", List.of(HullItemType.BRIDGE)));
        assertEquals(Set.of(HullItemType.BRIDGE), ModifierSources.all().get(MODIFIER).parts());
    }

    @Test
    void releasingDropsTheOwnersModifiersAndLeavesTheRestAsTheyWere() {
        ModifierSources.reserve(MODIFIER, OWNER, List.of(HullItemType.BRIDGE));
        ModifierSources.reserve("OTHER_TEST", "storm_front", HullItemType.sections());
        Map<String, ModifierSources.Source> unchanged = ModifierSources.all();

        ModifierSources.release("nobody");

        assertSame(unchanged, ModifierSources.all());

        ModifierSources.release(OWNER);

        assertFalse(ModifierSources.isReserved(MODIFIER));
        assertEquals(Set.copyOf(HullItemType.sections()), ModifierSources.all().get("OTHER_TEST").parts());
    }
}
