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
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineImplicits;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
                .put(HullItemRows.row(RELIC, "armor_plating", "HULL_MULT:8:8; ARMOR_PERCENT:25:25").put("unique", "true"))
                .put(HullItemRows.row(OTHER_RELIC, "armor_plating", "HULL_MULT:6:10; FLUX_CAPACITY_MULT:5:5").put("unique", "true"))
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
    void onlyUniqueHullItemsCanRollTheRareOutcome() {
        assertEquals(CorruptionOutcome.UNIQUE_HULL_ITEM_OUTCOMES, ItemCorruption.corruptionOdds(relic(1L)).sharedOutcomes());
        assertEquals(CorruptionOutcome.NANOSWARM_OUTCOMES, ItemCorruption.corruptionOdds(plate(1L)).sharedOutcomes());
        assertNull(ItemCorruption.reforgeAsRareBase(store, plate(2L), new Random(2L)));
    }

    @Test
    void aCorruptedHullItemKeepsItsStateThroughItemData() {
        Item plate = plate(5L);
        List<RolledModifier> rolledImplicits = plate.implicits();
        assertNotNull(ItemCrafting.rerollFundamentals(plate, new Random(5L)));
        assertNotEquals(rolledImplicits, plate.implicits());
        plate.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);

        Item decoded = ItemData.parse(ItemData.of(plate).encode()).create("copy");

        assertEquals(CorruptionOutcome.IMPLICIT_REPLACED, decoded.corruption());
        assertEquals(plate.implicits(), decoded.implicits());
        assertEquals(plate.explicits(), decoded.explicits());
    }

    @Test
    void aCorruptedUniqueHullItemCanBecomeARareOfItsSectionBase() {
        Set<Integer> modifierCounts = new HashSet<>();
        for (long seed = 0; seed < 40; seed++) {
            Item relic = relic(seed);
            List<RolledModifier> implicitsBefore = relic.implicits();

            Item reforged = ItemCorruption.reforgeAsRareBase(store, relic, new Random(seed));

            assertNotNull(reforged);
            assertEquals(PLATE, reforged.definitionId());
            assertEquals(relic.id(), reforged.id());
            assertSame(reforged, store.find(relic.id()));
            assertEquals(ItemRarity.RARE, reforged.rarity());
            assertEquals(implicitsBefore, reforged.implicits(), "the unique's implicits carry over");
            modifierCounts.add(reforged.explicits().size());
        }
        assertEquals(Set.of(3, 4), modifierCounts);
    }

    @Test
    void theRareOutcomeLeavesTheReforgedItemCorrupted() {
        boolean reforged = false;
        Random random = new Random(11L);
        for (long seed = 0; seed < 60 && !reforged; seed++) {
            Item corrupted = ItemCorruption.corrupt(store, relic(seed), random, definition -> true);
            if (corrupted.corruption() == CorruptionOutcome.BECAME_RARE) {
                reforged = true;
                assertEquals(PLATE, corrupted.definitionId());
                assertTrue(corrupted.corrupted());
                assertEquals(Nanoswarm.CORRUPTION.color(), corrupted.frameColor());
            }
        }
        assertTrue(reforged);
    }

    @Test
    void aCorruptedSubroutineCanGainAnImplicitButNeverBecomesRare() {
        Set<CorruptionOutcome> seen = EnumSet.noneOf(CorruptionOutcome.class);
        Random random = new Random(5L);
        for (long seed = 0; seed < 80; seed++) {
            Item subroutine = store.add(ItemDefinitions.get(DOCTRINE), seed);

            Item corrupted = ItemCorruption.corrupt(store, subroutine, random, definition -> true);

            assertSame(subroutine, corrupted);
            assertEquals(DOCTRINE, corrupted.definitionId());
            assertTrue(corrupted.corrupted());
            assertNotEquals(ItemRarity.RARE, corrupted.rarity());
            seen.add(corrupted.corruption());
            if (corrupted.corruption() == CorruptionOutcome.IMPLICIT_ADDED) {
                assertEquals(List.of("SENSOR_STRENGTH_PERCENT"), corrupted.implicits().stream().flatMap(rolled -> rolled.effectNames().stream()).toList());
                assertEquals(1, corrupted.implicitLines(false).size());
                assertTrue(corrupted.skillEffects().stream().anyMatch(effect -> effect.effect().name().equals("SENSOR_STRENGTH_PERCENT")));
                assertEquals(corrupted.implicits(), new Subroutine(corrupted).implicits(), "the added implicit survives a reload");
            } else {
                assertTrue(corrupted.implicits().isEmpty());
            }
        }
        assertEquals(EnumSet.of(CorruptionOutcome.NOTHING, CorruptionOutcome.IMPLICIT_ADDED), seen,
                "a doctrine has no modifiers to reroll, and the rare outcome only corrupts it");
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
    void theHullItemCorruptionPoolLeavesOutEverySectionsOwnImplicit() {
        assertEquals(Set.of(HULL_CORRUPTION_IMPLICIT, HULL_CORRUPTION_IMPLICIT + "_TIER_2", HULL_CORRUPTION_IMPLICIT + "_TIER_3",
                        RANGED_HULL_CORRUPTION_IMPLICIT, RANGED_HULL_CORRUPTION_IMPLICIT + "_TIER_2", RANGED_HULL_CORRUPTION_IMPLICIT + "_TIER_3"),
                ItemImplicits.corruptionPool().stream().map(Modifier::id).collect(Collectors.toSet()));
    }

    @Test
    void anotherSectionsImplicitFromAnOlderSaveStillLoads() {
        Item item = plate(3L);
        item.replaceImplicits(List.of(new RolledModifier("FLUX_DISSIPATION_PERCENT", ModifierSlot.IMPLICIT, List.of(new RolledLine("FLUX_DISSIPATION_PERCENT", 15f)))));
        item.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);

        Item reloaded = new HullItem(item);

        assertEquals("FLUX_DISSIPATION_PERCENT", reloaded.implicits().get(0).modifierId());
        assertEquals(1, reloaded.implicitLines(false).size());
        assertTrue(reloaded.skillEffects().stream().anyMatch(effect -> effect.effect().name().equals("FLUX_DISSIPATION_PERCENT")));
    }

    @Test
    void aReplacedHullItemImplicitCanComeFromTheCorruptionOnlyPool() {
        Item item = null;
        Random random = new Random(9L);
        for (long seed = 0; seed < 40 && item == null; seed++) {
            Item candidate = plate(seed);
            assertTrue(ItemCorruption.replaceImplicit(candidate, random));
            if (candidate.implicits().get(0).modifierId().equals(HULL_CORRUPTION_IMPLICIT)) {
                item = candidate;
            }
        }
        assertNotNull(item);
        item.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);

        assertEquals(7f, item.implicits().get(0).lines().get(0).magnitude());
        assertTrue(item.skillEffects().stream().anyMatch(effect -> effect.effect().name().equals("CARGO_CAPACITY_PERCENT")));
        Item reloaded = new HullItem(item);
        assertEquals(HULL_CORRUPTION_IMPLICIT, reloaded.implicits().get(0).modifierId());
        assertEquals(1, reloaded.implicitLines(false).size());
    }

    @Test
    void randomisedValuesCanLandUpToAThirdPastTheirUsualRange() {
        boolean beyondRange = false;
        for (long seed = 0; seed < 80; seed++) {
            Item item = plate(seed);
            ItemCorruption.randomiseValues(item, new Random(seed), ItemCorruption.CORRUPTION_RANGE_STRETCH);
            for (RolledModifier rolled : item.explicits()) {
                ModifierLine line = item.definition().poolEntryFor(rolled.modifierId()).modifier().line();
                float magnitude = rolled.lines().get(0).magnitude();
                ModifierLine widened = line.widened(ItemCorruption.CORRUPTION_RANGE_STRETCH);
                assertTrue(magnitude >= widened.min() && magnitude <= widened.max(), rolled.toString());
                beyondRange |= magnitude < line.min() || magnitude > line.max();
            }
        }
        assertTrue(beyondRange);
    }

    @Test
    void widenedRangesStretchBothBoundsAwayFromTheMiddleAndKeepTheirPrecision() {
        ModifierLine positive = ModifierLine.range("ARMOR_PERCENT", 10f, 20f).widened(0.35f);
        ModifierLine negative = ModifierLine.range("SHIELD_DAMAGE_TAKEN_MULT", -15f, -10f).widened(0.35f);
        ModifierLine decimal = ModifierLine.range("HULL_MULT", 0.2f, 0.4f).widened(0.35f);

        assertEquals(7f, positive.min());
        assertEquals(27f, positive.max());
        assertEquals(-20f, negative.min());
        assertEquals(-6f, negative.max());
        assertEquals(0.1f, decimal.min(), 1e-5f);
        assertEquals(0.5f, decimal.max(), 1e-5f);
        ModifierLine small = ModifierLine.range("BURN_LEVEL_FLAT", 1f, 2f).widened(0.35f);
        ModifierLine smallNegative = ModifierLine.range("SHIELD_DAMAGE_TAKEN_MULT", -3f, -1f).widened(0.35f);
        assertEquals(1f, small.min(), "a positive range never reaches zero");
        assertEquals(3f, small.max());
        assertEquals(-4f, smallNegative.min());
        assertEquals(-1f, smallNegative.max(), "a negative range never reaches zero");
    }

    @Test
    void randomisedModifiersAreDifferentButKeepAFixedOne() {
        for (long seed = 0; seed < 30; seed++) {
            Item item = plate(seed);
            if (item.explicits().size() < ItemCrafting.MIN_IMMUTABLE_MODIFIERS) {
                continue;
            }
            ItemCrafting.makeImmutable(item, new Random(seed), Set.of());
            RolledModifier locked = item.explicits().stream().filter(RolledModifier::immutable).findFirst().orElseThrow();
            Set<String> before = new HashSet<>(item.explicits().stream().map(RolledModifier::modifierId).toList());

            assertNotNull(ItemCrafting.randomiseModifiers(store, item, new Random(seed + 100), definition -> true));

            assertTrue(item.explicits().contains(locked));
            List<String> after = item.explicits().stream().map(RolledModifier::modifierId).toList();
            assertEquals(after.size(), new HashSet<>(after).size(), "no duplicate effects");
            assertTrue(item.explicits().stream().filter(modifier -> modifier.slot() == locked.slot()).count() <= AffixLayout.MAX_PER_SIDE);
            assertFalse(before.equals(new HashSet<>(after)) && after.size() > 1, "the effects change");
        }
    }

    @Test
    void anOutcomeThatCannotHappenSharesItsChanceWithTheOthers() {
        CorruptionOdds odds = CorruptionOdds.shared(List.of(CorruptionOutcome.NOTHING, CorruptionOutcome.IMPLICIT_ADDED, CorruptionOutcome.BECAME_RARE));
        Item item = plate(1L);
        Map<CorruptionOutcome, Integer> counts = new EnumMap<>(CorruptionOutcome.class);
        Random random = new Random(4L);
        int trials = 30_000;
        for (int trial = 0; trial < trials; trial++) {
            ItemCorruption.Result result = ItemCorruption.roll(odds, random, outcome -> outcome == CorruptionOutcome.BECAME_RARE ? null : item);
            counts.merge(result.outcome(), 1, Integer::sum);
        }
        assertNull(counts.get(CorruptionOutcome.BECAME_RARE));
        assertEquals(0.5, counts.get(CorruptionOutcome.NOTHING) / (double) trials, 0.01);
        assertEquals(0.5, counts.get(CorruptionOutcome.IMPLICIT_ADDED) / (double) trials, 0.01);
        assertNull(ItemCorruption.roll(odds, random, outcome -> null), "nothing applies when every outcome fails");
    }

    @Test
    void aFixedChanceKeepsItsShareAndHandsItToTheSharedOutcomesWhenItCannotHappen() {
        CorruptionOdds odds = CorruptionOdds.shared(List.of(CorruptionOutcome.NOTHING, CorruptionOutcome.IMPLICIT_ADDED))
                .withFixedChance(CorruptionOutcome.NODE_ADDED, 0.3f);
        Item item = plate(1L);
        Random random = new Random(6L);
        int trials = 30_000;
        int nodes = 0;
        int nothing = 0;
        for (int trial = 0; trial < trials; trial++) {
            CorruptionOutcome outcome = ItemCorruption.roll(odds, random, tried -> item).outcome();
            nodes += outcome == CorruptionOutcome.NODE_ADDED ? 1 : 0;
            nothing += outcome == CorruptionOutcome.NOTHING ? 1 : 0;
        }
        assertEquals(0.3, nodes / (double) trials, 0.01);
        assertEquals(0.35, nothing / (double) trials, 0.01);

        nothing = 0;
        for (int trial = 0; trial < trials; trial++) {
            CorruptionOutcome outcome = ItemCorruption.roll(odds, random, tried -> tried == CorruptionOutcome.NODE_ADDED ? null : item).outcome();
            assertNotEquals(CorruptionOutcome.NODE_ADDED, outcome);
            nothing += outcome == CorruptionOutcome.NOTHING ? 1 : 0;
        }
        assertEquals(0.5, nothing / (double) trials, 0.01);
    }

    @Test
    void onlyAnItemCorruptedOnceCanBeTwiceCorrupted() {
        Item item = plate(2L);
        assertFalse(ItemCorruption.canTwiceCorrupt(item));
        assertNull(ItemCorruption.twiceCorrupt(store, item, new Random(1L), definition -> true));
        assertNull(item.twiceCorruption());

        item.corrupt(CorruptionOutcome.NOTHING);
        assertTrue(ItemCorruption.canTwiceCorrupt(item));
        ItemCorruption.Result result = ItemCorruption.twiceCorrupt(store, item, new Random(1L), definition -> true);

        assertNotNull(result);
        assertTrue(result.item().twiceCorrupted());
        assertFalse(ItemCorruption.canTwiceCorrupt(result.item()));
        assertNull(ItemCorruption.twiceCorrupt(store, result.item(), new Random(2L), definition -> true));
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
    void twoCorruptedImplicitsReplaceAllOfTheItemsImplicits() {
        for (long seed = 0; seed < 30; seed++) {
            Item item = plate(seed);

            assertTrue(ItemCorruption.replaceImplicitsWithTwo(item, new Random(seed)));
            item.corrupt(CorruptionOutcome.NOTHING);
            item.twiceCorrupt(CorruptionOutcome.TWO_IMPLICITS);

            List<String> ids = item.implicits().stream().map(RolledModifier::modifierId).toList();
            assertEquals(Set.of("CARGO_CAPACITY_PERCENT", "FLUX_CAPACITY_PERCENT"),
                    item.implicits().stream().flatMap(rolled -> rolled.effectNames().stream()).collect(Collectors.toSet()));
            Item reloaded = new HullItem(item);
            assertEquals(ids, reloaded.implicits().stream().map(RolledModifier::modifierId).toList(), "the two implicits are never remapped back");
        }
    }

    @Test
    void twoImplicitsCannotHappenWithoutTwoDifferentEffectsToRoll() {
        Item subroutine = store.add(ItemDefinitions.get(DOCTRINE), 1L);

        assertFalse(ItemCorruption.replaceImplicitsWithTwo(subroutine, new Random(1L)));
        assertTrue(subroutine.implicits().isEmpty());
    }

    @Test
    void twiceCorruptedValuesCanLandHalfPastTheirUsualRange() {
        boolean beyondOnceCorrupted = false;
        for (long seed = 0; seed < 120; seed++) {
            Item item = plate(seed);
            assertSame(item, ItemCorruption.randomiseValues(item, new Random(seed), ItemCorruption.TWICE_CORRUPTION_RANGE_STRETCH));
            for (RolledModifier rolled : item.explicits()) {
                ModifierLine line = item.definition().poolEntryFor(rolled.modifierId()).modifier().line();
                float magnitude = rolled.lines().get(0).magnitude();
                ModifierLine widened = line.widened(ItemCorruption.TWICE_CORRUPTION_RANGE_STRETCH);
                ModifierLine onceWidened = line.widened(ItemCorruption.CORRUPTION_RANGE_STRETCH);
                assertTrue(magnitude >= widened.min() && magnitude <= widened.max(), rolled.toString());
                beyondOnceCorrupted |= magnitude < onceWidened.min() || magnitude > onceWidened.max();
            }
        }
        assertTrue(beyondOnceCorrupted);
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

    @Test
    void aRowStartingAtALaterTierOnlyJoinsThatTierAndTheOnesAboveIt() throws Exception {
        String tierTwoAura = "AURA_AREA_OF_EFFECT_PERCENT_CORRUPTION_IMPLICIT_TIER_2";
        String tierThreeAura = "AURA_AREA_OF_EFFECT_PERCENT_CORRUPTION_IMPLICIT_TIER_3";
        String tierThreeOnly = "AURA_EFFECT_PERCENT_CORRUPTION_IMPLICIT_TIER_3";
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(HULL_CORRUPTION_IMPLICIT, "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:7:7", ""))
                .put(HullItemRows.modifierRow(tierTwoAura, "implicit", "hull_item", "AURA_AREA_OF_EFFECT_PERCENT:10:10", ""))
                .put(HullItemRows.modifierRow(tierThreeAura, "implicit", "hull_item", "AURA_AREA_OF_EFFECT_PERCENT:15:15", ""))
                .put(HullItemRows.modifierRow(tierThreeOnly, "implicit", "hull_item", "AURA_EFFECT_PERCENT:10:10", "")));
        TestImplicits.load(sectionRows(), new JSONArray()
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + HULL_CORRUPTION_IMPLICIT))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + tierTwoAura).put(CorruptionTier.FIRST_TIER_COLUMN, "2")
                        .put(CorruptionTier.THIRD.overrideColumn(), "@" + tierThreeAura))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + tierThreeOnly).put(CorruptionTier.FIRST_TIER_COLUMN, "3")), null);

        assertEquals(Set.of(HULL_CORRUPTION_IMPLICIT, HULL_CORRUPTION_IMPLICIT + "_TIER_2", HULL_CORRUPTION_IMPLICIT + "_TIER_3", tierTwoAura, tierThreeAura, tierThreeOnly),
                ItemImplicits.corruptionPool().stream().map(Modifier::id).collect(Collectors.toSet()));
        assertEquals(CorruptionTier.SECOND, ItemImplicits.corruptionTier(tierTwoAura));
        assertEquals(CorruptionTier.THIRD, ItemImplicits.corruptionTier(tierThreeAura));
        assertEquals(CorruptionTier.THIRD, ItemImplicits.corruptionTier(tierThreeOnly));

        Map<CorruptionTier, Set<String>> rolledByTier = new EnumMap<>(CorruptionTier.class);
        Random random = new Random(3L);
        Item item = plate(1L);
        List<RolledModifier> implicits = item.implicits();
        for (int trial = 0; trial < 4_000; trial++) {
            assertTrue(ItemCorruption.addImplicit(item, random));
            String added = item.implicits().get(item.implicits().size() - 1).modifierId();
            rolledByTier.computeIfAbsent(item.implicitCorruptionTier(added), tier -> new HashSet<>()).add(added);
            item.replaceImplicits(implicits);
        }
        assertEquals(Set.of(HULL_CORRUPTION_IMPLICIT), rolledByTier.get(CorruptionTier.FIRST));
        assertEquals(Set.of(HULL_CORRUPTION_IMPLICIT + "_TIER_2", tierTwoAura), rolledByTier.get(CorruptionTier.SECOND));
        assertEquals(Set.of(HULL_CORRUPTION_IMPLICIT + "_TIER_3", tierThreeAura, tierThreeOnly), rolledByTier.get(CorruptionTier.THIRD));
    }

    @Test
    void rarerCorruptionImplicitTiersRollLessOften() throws Exception {
        String firstTier = "CARGO_CAPACITY_PERCENT_CORRUPTION_IMPLICIT";
        String secondTier = "CARGO_CAPACITY_PERCENT_CORRUPTION_IMPLICIT_TIER_2";
        String handMadeThirdTier = "CARGO_CAPACITY_PERCENT_CORRUPTION_IMPLICIT_HAND_MADE";
        ItemModifiers.register(new JSONArray()
                .put(HullItemRows.modifierRow(firstTier, "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:5:5", ""))
                .put(HullItemRows.modifierRow(handMadeThirdTier, "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:12:12", "")));
        TestImplicits.load(sectionRows(), new JSONArray()
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@" + firstTier).put(CorruptionTier.THIRD.overrideColumn(), "@" + handMadeThirdTier)), null);
        assertEquals(CorruptionTier.FIRST, ItemImplicits.corruptionTier(firstTier));
        assertEquals(CorruptionTier.SECOND, ItemImplicits.corruptionTier(secondTier));
        assertEquals(CorruptionTier.THIRD, ItemImplicits.corruptionTier(handMadeThirdTier));
        assertEquals(CorruptionTier.SECOND.scaledFrom(CorruptionTier.FIRST, ItemImplicits.anyById(firstTier)).lines(), ItemImplicits.anyById(secondTier).lines(),
                "tier 2 is generated from tier 1 at its multiplier");
        assertNull(ItemImplicits.anyById(firstTier + "_TIER_3"), "a hand-made row replaces the generated tier");

        Map<CorruptionTier, Integer> counts = new EnumMap<>(CorruptionTier.class);
        Random random = new Random(8L);
        int trials = 20_000;
        Item item = plate(1L);
        List<RolledModifier> implicits = item.implicits();
        for (int trial = 0; trial < trials; trial++) {
            assertTrue(ItemCorruption.addImplicit(item, random));
            counts.merge(item.implicitCorruptionTier(item.implicits().get(item.implicits().size() - 1).modifierId()), 1, Integer::sum);
            item.replaceImplicits(implicits);
        }
        assertTrue(counts.get(CorruptionTier.FIRST) > counts.get(CorruptionTier.SECOND), counts.toString());
        assertTrue(counts.get(CorruptionTier.SECOND) > counts.get(CorruptionTier.THIRD), counts.toString());
        assertTrue(counts.get(CorruptionTier.THIRD) > 0, counts.toString());

        Item corrupted = plate(2L);
        corrupted.replaceImplicits(List.of(new RolledModifier(secondTier, ModifierSlot.IMPLICIT, List.of(new RolledLine("CARGO_CAPACITY_PERCENT", 8f)))));
        corrupted.corrupt(CorruptionOutcome.IMPLICIT_REPLACED);
        Item reloaded = new HullItem(corrupted);
        assertEquals(secondTier, reloaded.implicits().get(0).modifierId());
        assertEquals(1, reloaded.implicitLines(false).size(), "a generated tier resolves after a reload");
    }
}
