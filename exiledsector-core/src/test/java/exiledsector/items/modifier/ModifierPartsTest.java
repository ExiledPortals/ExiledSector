package exiledsector.items.modifier;

import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.Modifier;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModifierPartsTest {

    private static final String BRIDGE_PREFIX = "HULL_PERCENT_TEST";
    private static final String SHARED_SUFFIX = "ARMOR_PERCENT_TEST";
    private static final String UNIQUE_MODIFIER = "FLUX_CAPACITY_MULT_TEST";
    private static final String BRIDGE_IMPLICIT = "TOP_SPEED_PERCENT_TEST_IMPLICIT";
    private static final String CORRUPTION_IMPLICIT = "CARGO_CAPACITY_PERCENT_TEST_IMPLICIT";
    private static final String RESERVED = "TIMEFLOW_PERCENT_TEST";
    private static final String UNUSED = "HULL_MULT_TEST";
    private static final String OWNER = "biome:test";
    private static final Set<HullItemType> EVERY_PART = Set.copyOf(HullItemType.sections());

    @BeforeEach
    void register() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(BRIDGE_PREFIX, "prefix", "HULL_PERCENT:4:6", "Sturdy"))
                .put(HullItemRows.modifierRow(SHARED_SUFFIX, "suffix", "ARMOR_PERCENT:4:6", "Plating"))
                .put(HullItemRows.modifierRow(UNIQUE_MODIFIER, "unique", "FLUX_CAPACITY_MULT:4:6", ""))
                .put(HullItemRows.modifierRow(BRIDGE_IMPLICIT, "implicit", "TOP_SPEED_PERCENT:4:6", ""))
                .put(HullItemRows.modifierRow(CORRUPTION_IMPLICIT, "implicit", "CARGO_CAPACITY_PERCENT:4:6", ""))
                .put(HullItemRows.modifierRow(RESERVED, "prefix", "TIMEFLOW_PERCENT:3:5", "Chronal"))
                .put(HullItemRows.modifierRow(UNUSED, "suffix", "HULL_MULT:4:6", "Spare")));
        ItemDefinitions.register(List.of(
                TestItemDefinition.definition("test_bridge", HullItemType.BRIDGE).prefixes(modifier(BRIDGE_PREFIX)).suffixes(modifier(SHARED_SUFFIX)).build(),
                TestItemDefinition.definition("test_reactor", HullItemType.REACTOR).suffixes(modifier(SHARED_SUFFIX)).build(),
                TestItemDefinition.definition("test_relic", HullItemType.ARMOR_PLATING).unique().uniqueModifiers(modifier(UNIQUE_MODIFIER)).build()));
    }

    private static Modifier modifier(String modifierId) {
        return ItemModifiers.get(modifierId);
    }

    private static Set<HullItemType> partsOf(String modifierId) {
        return ModifierParts.index().partsByModifier().getOrDefault(modifierId, Set.of());
    }

    private static void registerImplicits() throws Exception {
        TestImplicits.load(new JSONArray().put(new JSONObject().put("section", "bridge").put("implicits", "@" + BRIDGE_IMPLICIT)),
                new JSONArray().put(new JSONObject().put(CorruptionImplicitPool.IMPLICIT_COLUMN, "@" + CORRUPTION_IMPLICIT)), null);
    }

    @Test
    void eachPoolAndUniqueDefinitionAddsItsOwnPart() {
        assertEquals(Set.of(HullItemType.BRIDGE), partsOf(BRIDGE_PREFIX));
        assertEquals(Set.of(HullItemType.BRIDGE, HullItemType.REACTOR), partsOf(SHARED_SUFFIX));
        assertEquals(Set.of(HullItemType.ARMOR_PLATING), partsOf(UNIQUE_MODIFIER));
        assertEquals(Set.of(), partsOf(UNUSED));
        assertTrue(ModifierParts.index().modifiers(HullItemType.REACTOR).stream().anyMatch(modifier -> modifier.id().equals(SHARED_SUFFIX)));
    }

    @Test
    void corruptionCanPutACorruptionImplicitOnEveryPartButAPartImplicitStaysOnItsOwnPart() throws Exception {
        registerImplicits();

        assertEquals(EVERY_PART, partsOf(CORRUPTION_IMPLICIT));
        assertEquals(Set.of(HullItemType.BRIDGE), partsOf(BRIDGE_IMPLICIT));
        assertTrue(ModifierParts.index().modifiers(HullItemType.FLIGHT_DECK).stream().noneMatch(modifier -> modifier.id().equals(BRIDGE_IMPLICIT)));
    }

    @Test
    void aSourceAddsThePartsItReservedForUntilItReleasesThem() {
        ModifierSources.reserve(RESERVED, OWNER, Set.of(HullItemType.REACTOR));
        ModifierSources.reserve(RESERVED, OWNER, Set.of(HullItemType.PHASE_COIL));

        assertEquals(EnumSet.of(HullItemType.REACTOR, HullItemType.PHASE_COIL), partsOf(RESERVED));

        ModifierSources.release(OWNER);

        assertEquals(Set.of(), partsOf(RESERVED));
    }

    @Test
    void theIndexIsReusedUntilItsDataChanges() {
        ModifierParts.Index first = ModifierParts.index();

        assertSame(first, ModifierParts.index());

        ModifierSources.reserve(RESERVED, OWNER, Set.of(HullItemType.BRIDGE));
        ModifierParts.Index reserved = ModifierParts.index();

        assertNotSame(first, reserved);
        assertEquals(Set.of(HullItemType.BRIDGE), reserved.partsByModifier().get(RESERVED));

        ItemDefinitions.register(List.of(TestItemDefinition.definition("test_coil", HullItemType.PHASE_COIL).prefixes(modifier(BRIDGE_PREFIX)).build()));

        assertEquals(Set.of(HullItemType.PHASE_COIL), partsOf(BRIDGE_PREFIX));
    }

    @Test
    void aSubroutinePartIsLeftOutOfTheHullItemIndex() {
        ModifierSources.reserve(RESERVED, OWNER, Set.of(HullItemType.SUBROUTINE, HullItemType.BRIDGE));

        assertEquals(Set.of(HullItemType.BRIDGE), partsOf(RESERVED));
        assertEquals(List.of(), ModifierParts.index().modifiers(HullItemType.SUBROUTINE));
    }
}
