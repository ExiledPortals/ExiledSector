package exiledsector.items.crafting;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemCodec;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierSources;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemForgingGraftTest {

    private static final String PLATE = "graft_plate";
    private static final String REACTOR = "graft_reactor";
    private static final String ENGINE = "graft_engine";
    private static final String SHIELDS = "graft_shields";
    private static final String RELIC = "graft_relic";
    private static final String PHASE = "graft_phase";
    private static final String INLINE_COOLDOWN = "PHASE_CLOAK_COOLDOWN_PERCENT";
    private static final String PLATE_ARMOR = "T_PLATE_ARMOR";
    private static final String PLATE_HULL = "T_PLATE_HULL";
    private static final String PLATE_EMP = "T_PLATE_EMP";
    private static final String PLATE_SENSOR = "T_PLATE_SENSOR";
    private static final String REACTOR_VENTS = "T_REACTOR_VENTS";
    private static final String REACTOR_ARMOR = "T_REACTOR_ARMOR";
    private static final String REACTOR_FLUX = "T_REACTOR_FLUX";
    private static final String REACTOR_RESONANT = "T_REACTOR_RESONANT";
    private static final String ENGINE_SPEED = "T_ENGINE_SPEED";
    private static final String ENGINE_TURN = "T_ENGINE_TURN";
    private static final String ENGINE_FUEL = "T_ENGINE_FUEL";
    private static final String SHIELD_UPKEEP = "T_SHIELD_UPKEEP";
    private static final String RELIC_TIMEFLOW = "T_RELIC_TIMEFLOW";
    private static final String BIOME_VENTS = "T_BIOME_VENTS";
    private static final int SEEDS = 40;

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(PLATE_ARMOR, "prefix", "ARMOR_PERCENT:6:9", "Armored"))
                .put(HullItemRows.modifierRow(PLATE_HULL, "prefix", "HULL_PERCENT:4:6", "Hulled").put(ItemModifiers.EXCLUSIVE_GROUPS_COLUMN, "plating"))
                .put(HullItemRows.modifierRow(PLATE_EMP, "suffix", "EMP_DAMAGE_TAKEN_PERCENT:-25:-20", "Grounded"))
                .put(HullItemRows.modifierRow(PLATE_SENSOR, "suffix", "SENSOR_PROFILE_PERCENT:-10:-5", "Hidden"))
                .put(HullItemRows.modifierRow(REACTOR_VENTS, "prefix", "VENT_RATE_PERCENT:10:20", "Vented"))
                .put(HullItemRows.modifierRow(REACTOR_ARMOR, "prefix", "ARMOR_PERCENT:1:2", "Lined"))
                .put(HullItemRows.modifierRow(REACTOR_FLUX, "suffix", "FLUX_CAPACITY_MULT:4:6", "Charged"))
                .put(HullItemRows.modifierRow(REACTOR_RESONANT, "suffix", "SOCKETED_HULL_ITEM_EFFECT_PERCENT:5:10", "Resonant"))
                .put(HullItemRows.modifierRow(ENGINE_SPEED, "prefix", "TOP_SPEED_PERCENT:5:10", "Quick").put(ItemModifiers.EXCLUSIVE_GROUPS_COLUMN, "plating"))
                .put(HullItemRows.modifierRow(ENGINE_TURN, "prefix", "MANEUVERABILITY_PERCENT:5:10", "Nimble"))
                .put(HullItemRows.modifierRow(ENGINE_FUEL, "suffix", "FUEL_USE_MULT:-10:-5", "Frugal"))
                .put(HullItemRows.modifierRow(SHIELD_UPKEEP, "suffix", "SHIELD_UPKEEP_MULT:-10:-5", "Efficient"))
                .put(HullItemRows.modifierRow(RELIC_TIMEFLOW, "prefix", "TIMEFLOW_PERCENT:3:5", "Hasted"))
                .put(HullItemRows.modifierRow(BIOME_VENTS, "suffix", "VENT_RATE_PERCENT:1:2", "Biomed")));
        ItemDefinitions.register(new JSONArray()
                .put(HullItemRows.row(PLATE, "armor_plating", "@T_PLATE_ARMOR; @T_PLATE_HULL", "@T_PLATE_EMP; @T_PLATE_SENSOR"))
                .put(HullItemRows.row(REACTOR, "reactor", "@T_REACTOR_VENTS; @T_REACTOR_ARMOR", "@T_REACTOR_FLUX; @T_REACTOR_RESONANT"))
                .put(HullItemRows.row(ENGINE, "engine_room", "@T_ENGINE_SPEED; @T_ENGINE_TURN", "@T_ENGINE_FUEL"))
                .put(HullItemRows.row(SHIELDS, "shield_generator", "", "@T_SHIELD_UPKEEP"))
                .put(HullItemRows.row(PHASE, "phase_coil", INLINE_COOLDOWN + ":-10:-5"))
                .put(HullItemRows.row(RELIC, "bridge", "@T_RELIC_TIMEFLOW", "").put("unique", "TRUE")));
        ModifierSources.reserve(ENGINE_FUEL, "biome:test", ItemKind.sectionItemTypes());
        ModifierSources.reserve(BIOME_VENTS, "biome:test", ItemKind.sectionItemTypes());
    }

    @AfterEach
    void tearDown() {
        ModifierSources.clear();
        ItemDefinitions.clear();
        ItemModifiers.clear();
    }

    private static RolledModifier rolled(String modifierId, long seed) {
        return RolledModifier.roll(ItemModifiers.get(modifierId), new Random(seed));
    }

    private static Item plate(String... modifierIds) {
        List<RolledModifier> modifiers = new ArrayList<>();
        for (String modifierId : modifierIds) {
            modifiers.add(rolled(modifierId, modifierIds.length));
        }
        return Item.create("plate", PLATE, 1L, modifiers);
    }

    private static Set<String> graftedIds(ItemKind sourceType, String... present) {
        Set<String> seen = new HashSet<>();
        Random random = new Random(1L);
        for (int attempt = 0; attempt < SEEDS; attempt++) {
            RolledModifier added = ItemForging.graft(plate(present), sourceType, random);
            assertNotNull(added);
            seen.add(added.modifierId());
        }
        return seen;
    }

    @Test
    void graftOffersEveryOtherHullItemTypeWithAModifierToGiveButNeverTheItemsOwn() {
        Item item = plate(PLATE_ARMOR);

        assertEquals(List.of(ItemKind.ENGINE_ROOM, ItemKind.REACTOR, ItemKind.SHIELD_GENERATOR, ItemKind.PHASE_COIL), ItemForging.graftTypes(item));
        assertEquals(List.of(ForgeChoice.itemType(ItemKind.ENGINE_ROOM), ForgeChoice.itemType(ItemKind.REACTOR),
                ForgeChoice.itemType(ItemKind.SHIELD_GENERATOR), ForgeChoice.itemType(ItemKind.PHASE_COIL)), ForgeOperation.GRAFT.choices(item));
        assertNull(ItemForging.graft(item, ItemKind.ARMOR_PLATING, new Random(1L)));
        assertFalse(ForgeOperation.GRAFT.apply(item, ForgeChoice.itemType(ItemKind.ARMOR_PLATING), new Random(1L)));
        assertEquals(List.of(PLATE_ARMOR), item.explicits().stream().map(RolledModifier::modifierId).toList());
    }

    @Test
    void aGraftAddsOnlyModifiersOfTheChosenTypeThatTheItemsOwnTypeCannotRoll() {
        assertEquals(Set.of(REACTOR_VENTS, REACTOR_FLUX), graftedIds(ItemKind.REACTOR, PLATE_SENSOR), "no shared armor effect, no part-bound line");
        assertEquals(Set.of(SHIELD_UPKEEP), graftedIds(ItemKind.SHIELD_GENERATOR, PLATE_SENSOR));
    }

    @Test
    void aGraftedModifierWorksAndShowsLikeTheItemsOwn() {
        Item item = plate(PLATE_ARMOR, PLATE_HULL);

        assertTrue(ForgeOperation.GRAFT.apply(item, ForgeChoice.itemType(ItemKind.REACTOR), new Random(3L)));

        RolledModifier grafted = item.explicits().get(2);
        assertEquals(REACTOR_FLUX, grafted.modifierId());
        assertTrue(grafted.grafted());
        assertEquals(ModifierSlot.SUFFIX, grafted.slot());
        assertSame(ItemModifiers.get(REACTOR_FLUX), item.explicitModifier(REACTOR_FLUX));
        assertTrue(item.skillEffects().stream().anyMatch(effect -> effect.effect().name().equals("FLUX_CAPACITY_MULT")));
        assertTrue(item.rolls().stream().filter(roll -> roll.roll().effectName().equals("FLUX_CAPACITY_MULT")).allMatch(roll -> roll.line() != null));
        assertEquals(1, item.explicitLines(grafted).size());
    }

    @Test
    void aGraftedModifierKeepsItsFlagAndResolvesAfterASaveRoundTrip() {
        Item item = plate(PLATE_SENSOR);
        RolledModifier added = ItemForging.graft(item, ItemKind.SHIELD_GENERATOR, new Random(1L));

        String saved = ItemCodec.modifiers(item.explicits());
        List<RolledModifier> loaded = ItemCodec.decodeModifiers(saved, PLATE);
        Item reloaded = Item.create("plate", PLATE, 1L, loaded);

        assertEquals(item.explicits(), reloaded.explicits());
        assertTrue(reloaded.explicits().contains(added));
        assertSame(ItemModifiers.get(SHIELD_UPKEEP), reloaded.explicitModifier(SHIELD_UPKEEP));
        assertNull(plate(PLATE_SENSOR).explicitModifier(SHIELD_UPKEEP), "only a grafted modifier resolves outside the item's pool");
    }

    @Test
    void aGraftFillsOnlyAnOpenSide() {
        assertEquals(Set.of(REACTOR_FLUX), graftedIds(ItemKind.REACTOR, PLATE_ARMOR, PLATE_HULL), "the prefixes are full");
        assertEquals(Set.of(REACTOR_VENTS), graftedIds(ItemKind.REACTOR, PLATE_ARMOR, PLATE_EMP, PLATE_SENSOR), "the suffixes are full");

        Item fullSuffixes = plate(PLATE_ARMOR, PLATE_EMP, PLATE_SENSOR);
        assertFalse(ItemForging.graftTypes(fullSuffixes).contains(ItemKind.SHIELD_GENERATOR), "shield generators give only suffixes");
    }

    @Test
    void aGraftRespectsExclusiveGroupsAndNeverAddsAModifierTwice() {
        assertEquals(Set.of(ENGINE_TURN), graftedIds(ItemKind.ENGINE_ROOM, PLATE_HULL), "top speed shares the plating group");

        Item item = plate(PLATE_ARMOR, PLATE_HULL);
        assertTrue(ForgeOperation.GRAFT.apply(item, ForgeChoice.itemType(ItemKind.REACTOR), new Random(1L)));
        assertFalse(ItemForging.graftTypes(item).contains(ItemKind.REACTOR), "the reactor's only suffix is already on it");
    }

    @Test
    void aGraftNeverAddsAReservedModifierNorOneSharingAReservedModifiersEffect() {
        assertFalse(ItemForging.graftTypes(plate(PLATE_ARMOR, PLATE_HULL)).contains(ItemKind.ENGINE_ROOM),
                "the engine room's only suffix is a reserved biome modifier");

        Item biome = plate(PLATE_ARMOR);
        biome.addExplicit(rolled(BIOME_VENTS, 1L));
        assertEquals(Set.of(REACTOR_FLUX), Set.copyOf(graftedFrom(biome, ItemKind.REACTOR)));
    }

    private static List<String> graftedFrom(Item source, ItemKind sourceType) {
        List<String> seen = new ArrayList<>();
        Random random = new Random(1L);
        for (int attempt = 0; attempt < SEEDS; attempt++) {
            Item fresh = Item.create("plate", PLATE, 1L, source.explicits());
            seen.add(ItemForging.graft(fresh, sourceType, random).modifierId());
        }
        return seen;
    }

    @Test
    void graftRefusesWhenNoOtherTypeHasAModifierThatFits() {
        Item full = plate(PLATE_ARMOR, PLATE_HULL, PLATE_EMP, PLATE_SENSOR);
        Item relic = Item.create("relic", RELIC, 1L, List.of(rolled(RELIC_TIMEFLOW, 1L)));

        for (Item item : List.of(full, relic)) {
            List<RolledModifier> before = item.explicits();
            assertEquals(List.of(), ForgeOperation.GRAFT.choices(item));
            assertFalse(ForgeOperation.GRAFT.verdict(item).allowed());
            assertFalse(ForgeOperation.GRAFT.apply(item, ForgeChoice.itemType(ItemKind.REACTOR), new Random(1L)));
            assertEquals(before, item.explicits());
        }
        assertEquals(ForgeOperation.REFUSAL_PREFIX + "graft", ForgeOperation.GRAFT.verdict(full).refusalKey());
    }

    @Test
    void corruptedItemsAreRefused() {
        Item corrupted = plate(PLATE_ARMOR);
        corrupted.corrupt(CorruptionOutcome.NOTHING);

        assertEquals(ForgeOperation.REFUSAL_PREFIX + "corrupted", ForgeOperation.GRAFT.verdict(corrupted).refusalKey());
        assertFalse(ForgeOperation.GRAFT.apply(corrupted, ForgeChoice.itemType(ItemKind.REACTOR), new Random(1L)));
    }

    @Test
    void aModifierFromAnInlinePoolEntryResolvesFromTheChosenTypesPool() {
        Item item = plate(PLATE_ARMOR);

        RolledModifier added = ItemForging.graft(item, ItemKind.PHASE_COIL, new Random(1L));

        assertEquals(INLINE_COOLDOWN, added.modifierId());
        assertNotNull(item.explicitModifier(INLINE_COOLDOWN));
        assertEquals(INLINE_COOLDOWN, item.explicitModifier(INLINE_COOLDOWN).line().effectName());
        assertEquals(item.explicits(), Item.create("plate", PLATE, 1L, ItemCodec.decodeModifiers(ItemCodec.modifiers(item.explicits()), PLATE)).explicits());
    }
}
