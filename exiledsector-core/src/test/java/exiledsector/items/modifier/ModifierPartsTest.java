package exiledsector.items.modifier;

import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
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
    private static final String UNIQUE_PREFIX = "FLUX_CAPACITY_MULT_TEST";
    private static final String BRIDGE_IMPLICIT = "TOP_SPEED_PERCENT_TEST_IMPLICIT";
    private static final String CORRUPTION_IMPLICIT = "CARGO_CAPACITY_PERCENT_TEST_IMPLICIT";
    private static final String RESERVED = "TIMEFLOW_PERCENT_TEST";
    private static final String UNUSED = "HULL_MULT_TEST";
    private static final String OWNER = "biome:test";
    private static final Set<ItemKind> EVERY_PART = Set.copyOf(ItemKind.sectionItemTypes());

    @BeforeEach
    void register() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(BRIDGE_PREFIX, "prefix", "HULL_PERCENT:4:6", "Sturdy"))
                .put(HullItemRows.modifierRow(SHARED_SUFFIX, "suffix", "ARMOR_PERCENT:4:6", "Plating"))
                .put(HullItemRows.modifierRow(UNIQUE_PREFIX, "prefix", "FLUX_CAPACITY_MULT:4:6", ""))
                .put(HullItemRows.modifierRow(BRIDGE_IMPLICIT, "implicit", "TOP_SPEED_PERCENT:4:6", ""))
                .put(HullItemRows.modifierRow(CORRUPTION_IMPLICIT, "implicit", "CARGO_CAPACITY_PERCENT:4:6", ""))
                .put(HullItemRows.modifierRow(RESERVED, "prefix", "TIMEFLOW_PERCENT:3:5", "Chronal"))
                .put(HullItemRows.modifierRow(UNUSED, "suffix", "HULL_MULT:4:6", "Spare")));
        ItemDefinitions.register(List.of(
                TestItemDefinition.definition("test_bridge", ItemKind.BRIDGE).prefixes(modifier(BRIDGE_PREFIX)).suffixes(modifier(SHARED_SUFFIX)).build(),
                TestItemDefinition.definition("test_reactor", ItemKind.REACTOR).suffixes(modifier(SHARED_SUFFIX)).build(),
                TestItemDefinition.definition("test_relic", ItemKind.ARMOR_PLATING).unique().prefixes(modifier(UNIQUE_PREFIX)).build()));
    }

    private static Modifier modifier(String modifierId) {
        return ItemModifiers.get(modifierId);
    }

    private static void registerImplicits() throws Exception {
        ItemImplicits.register(new JSONArray().put(new JSONObject().put("section", "bridge").put("implicits", "@" + BRIDGE_IMPLICIT)));
        ItemImplicits.registerCorruptionPool(new JSONArray()
                .put(new JSONObject().put(CorruptionImplicitPool.IMPLICIT_COLUMN, "@" + CORRUPTION_IMPLICIT)));
    }

    @Test
    void eachPoolAndUniqueDefinitionAddsItsOwnPart() {
        assertEquals(Set.of(ItemKind.BRIDGE), ModifierParts.parts(BRIDGE_PREFIX));
        assertEquals(Set.of(ItemKind.BRIDGE, ItemKind.REACTOR), ModifierParts.parts(SHARED_SUFFIX));
        assertEquals(Set.of(ItemKind.ARMOR_PLATING), ModifierParts.parts(UNIQUE_PREFIX));
        assertEquals(Set.of(), ModifierParts.parts(UNUSED));
        assertTrue(ModifierParts.modifiers(ItemKind.REACTOR).stream().anyMatch(modifier -> modifier.id().equals(SHARED_SUFFIX)));
    }

    @Test
    void corruptionCanPutACorruptionImplicitOnEveryPartButAPartImplicitStaysOnItsOwnPart() throws Exception {
        registerImplicits();

        assertEquals(EVERY_PART, ModifierParts.parts(CORRUPTION_IMPLICIT));
        assertEquals(Set.of(ItemKind.BRIDGE), ModifierParts.parts(BRIDGE_IMPLICIT));
        assertTrue(ModifierParts.modifiers(ItemKind.FLIGHT_DECK).stream().noneMatch(modifier -> modifier.id().equals(BRIDGE_IMPLICIT)));
    }

    @Test
    void aSourceAddsThePartsItReservedForUntilItReleasesThem() {
        ModifierSources.reserve(RESERVED, OWNER, Set.of(ItemKind.REACTOR));
        ModifierSources.reserve(RESERVED, OWNER, Set.of(ItemKind.PHASE_COIL));

        assertEquals(EnumSet.of(ItemKind.REACTOR, ItemKind.PHASE_COIL), ModifierParts.parts(RESERVED));

        ModifierSources.release(OWNER);

        assertEquals(Set.of(), ModifierParts.parts(RESERVED));
    }

    @Test
    void theIndexIsReusedUntilItsDataChanges() {
        ModifierParts.Index first = ModifierParts.index();

        assertSame(first, ModifierParts.index());

        ModifierSources.reserve(RESERVED, OWNER, Set.of(ItemKind.BRIDGE));
        ModifierParts.Index reserved = ModifierParts.index();

        assertNotSame(first, reserved);
        assertEquals(Set.of(ItemKind.BRIDGE), reserved.parts(RESERVED));

        ItemDefinitions.register(List.of(TestItemDefinition.definition("test_coil", ItemKind.PHASE_COIL).prefixes(modifier(BRIDGE_PREFIX)).build()));

        assertEquals(Set.of(ItemKind.PHASE_COIL), ModifierParts.parts(BRIDGE_PREFIX));
    }

    @Test
    void aSubroutinePartIsLeftOutOfTheHullItemIndex() {
        ModifierSources.reserve(RESERVED, OWNER, Set.of(ItemKind.SUBROUTINE, ItemKind.BRIDGE));

        assertEquals(Set.of(ItemKind.BRIDGE), ModifierParts.parts(RESERVED));
        assertEquals(List.of(), ModifierParts.modifiers(ItemKind.SUBROUTINE));
    }
}
