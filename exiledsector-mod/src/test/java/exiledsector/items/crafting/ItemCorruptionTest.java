package exiledsector.items.crafting;

import exiledsector.TestCsv;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.hull.HullItem;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.subroutine.SubroutineImplicits;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemCorruptionTest {

    private static final String PLATE = "plate";
    private static final String RELIC = "plate_relic";
    private static final String OTHER_RELIC = "plate_heirloom";
    private static final String DOCTRINE = "doctrine_test";
    private static final String SUBROUTINE_IMPLICIT = "SENSOR_STRENGTH_PERCENT_SUBROUTINE_IMPLICIT";
    private static final String HULL_CORRUPTION_IMPLICIT = "CARGO_CAPACITY_PERCENT_CORRUPTION_IMPLICIT";
    private static final String RANGED_HULL_CORRUPTION_IMPLICIT = "FLUX_CAPACITY_PERCENT_CORRUPTION_IMPLICIT";
    private final ItemStore store = new ItemStore();

    @BeforeEach
    void setUp() throws Exception {
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(SUBROUTINE_IMPLICIT, "implicit", "subroutine", "SENSOR_STRENGTH_PERCENT:5:10", ""))
                .put(HullItemRows.modifierRow(HULL_CORRUPTION_IMPLICIT, "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:7:7", ""))
                .put(HullItemRows.modifierRow(RANGED_HULL_CORRUPTION_IMPLICIT, "implicit", "hull_item", "FLUX_CAPACITY_PERCENT:10:20", "")));
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row(PLATE, "armor_plating", "HULL_MULT:4:6; FLUX_CAPACITY_MULT:4:6; FLUX_DISSIPATION_MULT:4:6",
                        "ARMOR_PERCENT:10:20; SHIELD_DAMAGE_TAKEN_MULT:-15:-10; BEAM_WEAPON_DAMAGE_PERCENT:10:15"))
                .put(HullItemRows.uniqueRow(RELIC, "armor_plating", "HULL_MULT:8:8; ARMOR_PERCENT:25:25"))
                .put(HullItemRows.uniqueRow(OTHER_RELIC, "armor_plating", "HULL_MULT:6:10; FLUX_CAPACITY_MULT:5:5"))
                .put(ItemFixtures.subroutineRow(DOCTRINE, SubroutineKind.DOCTRINE)));
        TestImplicits.load(sectionRows(), new JSONArray()
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + HULL_CORRUPTION_IMPLICIT))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + RANGED_HULL_CORRUPTION_IMPLICIT)), null);
        TestCsv.load(SubroutineImplicits.IMPLICIT_COLUMN, SubroutineImplicits.DATA_PATH,
                new JSONArray().put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + SUBROUTINE_IMPLICIT)), SubroutineImplicits::load);
    }

    private static JSONArray sectionRows() throws Exception {
        return new JSONArray()
                .put(new JSONObject().put("section", "armor_plating").put("implicits", "ARMOR_PERCENT:10:20"))
                .put(new JSONObject().put("section", "reactor").put("implicits", "FLUX_DISSIPATION_PERCENT:10:20"));
    }

    private Item plate(long seed) {
        return store.add(ItemDefinitions.get(PLATE), seed);
    }

    private Item relic(long seed) {
        return store.add(ItemDefinitions.get(RELIC), seed);
    }

    @Test
    void everyOutcomeCanHappenAndEachOneCorruptsTheItem() {
        Set<CorruptionOutcome> seen = EnumSet.noneOf(CorruptionOutcome.class);
        Random random = new Random(7L);
        for (long seed = 0; seed < 60; seed++) {
            Item item = plate(seed);
            Item corrupted = ItemCorruption.corrupt(store, item, random, definition -> true);
            assertTrue(corrupted.corrupted());
            seen.add(corrupted.corruption());
            for (Nanoswarm craftingItem : Nanoswarm.values()) {
                assertFalse(ItemCrafting.canUse(craftingItem, corrupted, definition -> true), craftingItem + " must not touch a corrupted item");
            }
        }
        assertEquals(EnumSet.copyOf(CorruptionOutcome.NANOSWARM_OUTCOMES), seen, "a nanoswarm never makes an item born corrupted");
    }

    @Test
    void aReplacedImplicitComesFromTheCorruptionPoolAndKeepsItsRangeAfterLoading() {
        Set<String> poolIds = ItemImplicits.corruptionPool().stream().map(Modifier::id).collect(Collectors.toSet());
        boolean rangedSeen = false;
        Random random = new Random(1L);
        for (long seed = 0; seed < 40; seed++) {
            Item item = plate(seed);
            assertTrue(ItemCorruption.replaceImplicit(item, random));
            item.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);

            RolledModifier replaced = item.implicits().get(0);
            assertTrue(poolIds.contains(replaced.modifierId()), replaced.modifierId() + " must come from the corruption pool");
            ModifierLine range = ItemImplicits.anyById(replaced.modifierId()).line();
            float magnitude = replaced.lines().get(0).magnitude();
            assertTrue(magnitude >= range.min() && magnitude <= range.max(), replaced.toString());
            rangedSeen |= replaced.modifierId().equals(RANGED_HULL_CORRUPTION_IMPLICIT);
            Item reloaded = new HullItem(item);
            assertEquals(replaced, reloaded.implicits().get(0), "a corrupted implicit is never remapped back");
            assertTrue(reloaded.headerLines().stream().anyMatch(line -> line.plain().equals("Corrupted")));
        }
        assertTrue(rangedSeen);
    }

    @Test
    void everyTwiceCorruptionOutcomeCanHappenAndTheItemStaysCorrupted() {
        Set<CorruptionOutcome> seen = EnumSet.noneOf(CorruptionOutcome.class);
        Random random = new Random(12L);
        for (long seed = 0; seed < 200; seed++) {
            Item relic = relic(seed);
            relic.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);

            ItemCorruption.Result result = ItemCorruption.twiceCorrupt(store, relic, random, definition -> true);

            assertNotNull(result);
            seen.add(result.outcome());
            Item twice = result.item();
            assertEquals(result.outcome(), twice.twiceCorruption());
            assertEquals(CorruptionOutcome.IMPLICIT_REPLACED, twice.corruption(), "the first corruption stays on the item");
            assertEquals(Nanoswarm.CORRUPTION.color(), twice.frameColor());
            switch (result.outcome()) {
                case DESTROYED -> assertNull(store.find(relic.id()));
                case BECAME_RARE -> {
                    assertEquals(PLATE, twice.definitionId());
                    assertSame(twice, store.find(relic.id()));
                }
                case BECAME_UNIQUE -> {
                    assertEquals(OTHER_RELIC, twice.definitionId());
                    assertSame(twice, store.find(relic.id()));
                }
                default -> assertSame(relic, twice);
            }
        }
        assertEquals(EnumSet.copyOf(CorruptionOutcome.TWICE_CORRUPTION_OUTCOMES), seen);
    }

    @Test
    void aTwiceCorruptedItemKeepsBothCorruptionsThroughItemData() {
        Item plate = plate(5L);
        plate.corrupt(CorruptionOutcome.VALUES_RANDOMISED);
        plate.twiceCorrupt(CorruptionOutcome.BECAME_RARE);

        Item decoded = ItemData.parse(ItemData.of(plate).encode()).create("copy");

        assertEquals(CorruptionOutcome.VALUES_RANDOMISED, decoded.corruption());
        assertEquals(CorruptionOutcome.BECAME_RARE, decoded.twiceCorruption());
        assertTrue(new HullItem(plate).twiceCorrupted());
    }
}
