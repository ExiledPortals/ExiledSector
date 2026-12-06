package exiledsector.items.modifier;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.TestItems;
import exiledsector.items.crafting.ItemCrafting;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import exiledsector.skills.tags.TagWeights;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AffixLayoutTest {

    private static final RolledLine PREFIX_CAPACITY = new RolledLine("FLUX_CAPACITY_MULT", 5f);
    private static final RolledLine PREFIX_DISSIPATION = new RolledLine("FLUX_DISSIPATION_MULT", 5f);
    private static final RolledLine SUFFIX_SHIELDS = new RolledLine("SHIELD_DAMAGE_TAKEN_MULT", -12f);
    private static final RolledLine SUFFIX_HULL = new RolledLine("HULL_MULT", 5f);
    private static final RolledLine RETIRED = new RolledLine("CARGO_CAPACITY_PERCENT", 10f);

    private ItemDefinition military;

    @BeforeEach
    void setUp() throws Exception {
        military = HullItemRows.registerMilitary();
    }

    private List<List<PoolEntry>> openSides(RolledLine... effects) {
        return AffixLayout.openSides(military, TestItems.explicits(military, List.of(effects)));
    }

    private boolean prefixesOpen(List<List<PoolEntry>> sides) {
        return sides.stream().anyMatch(side -> TestItems.isPrefix(military, side.get(0).effectName()));
    }

    private boolean suffixesOpen(List<List<PoolEntry>> sides) {
        return sides.stream().anyMatch(side -> TestItems.isSuffix(military, side.get(0).effectName()));
    }

    @Test
    void upToTwoEffectsIsCommonMoreIsRareAndUniqueDefinitionsAreAlwaysUnique() throws Exception {
        assertEquals(ItemRarity.COMMON, AffixLayout.rarityFor(military, 1));
        assertEquals(ItemRarity.COMMON, AffixLayout.rarityFor(military, 2));
        assertEquals(ItemRarity.RARE, AffixLayout.rarityFor(military, 3));
        assertEquals(ItemRarity.RARE, AffixLayout.rarityFor(military, 4));
        assertEquals(ItemRarity.COMMON, AffixLayout.rarityFor(null, 2));
        TestItemRows.register(new JSONArray().put(HullItemRows.row("relic", "reactor", "HULL_MULT:4:6").put("unique", "TRUE")));
        assertEquals(ItemRarity.UNIQUE, AffixLayout.rarityFor(ItemDefinitions.get("relic"), 1));
    }

    @Test
    void theSplitPutsTheOddEffectOnEitherSide() {
        assertEquals(1, AffixLayout.prefixCount(1, true));
        assertEquals(0, AffixLayout.prefixCount(1, false));
        assertEquals(1, AffixLayout.prefixCount(2, true));
        assertEquals(2, AffixLayout.prefixCount(3, true));
        assertEquals(1, AffixLayout.prefixCount(3, false));
        assertEquals(2, AffixLayout.prefixCount(4, false));
    }

    @Test
    void theModifierCountThresholdsFollowTheProposedOdds() {
        float oneEffectEnd = AffixLayout.ONE_EFFECT_CHANCE;
        float twoEffectsEnd = oneEffectEnd + AffixLayout.TWO_EFFECTS_CHANCE;
        float threeEffectsEnd = twoEffectsEnd + AffixLayout.THREE_EFFECTS_CHANCE;
        assertEquals(1, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, 0f));
        assertEquals(1, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, oneEffectEnd - 0.001f));
        assertEquals(2, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, oneEffectEnd));
        assertEquals(2, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, twoEffectsEnd - 0.001f));
        assertEquals(3, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, twoEffectsEnd));
        assertEquals(3, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, threeEffectsEnd - 0.001f));
        assertEquals(AffixLayout.MAX_EFFECTS, AffixLayout.rolledModifierCount(AffixLayout.DEFAULT_LIMITS, threeEffectsEnd));
    }

    @Test
    void aSideWithTwoEffectsIsClosedAndFourEffectsClosesBoth() {
        List<List<PoolEntry>> sides = openSides(PREFIX_CAPACITY, SUFFIX_SHIELDS, SUFFIX_HULL);
        assertTrue(prefixesOpen(sides));
        assertFalse(suffixesOpen(sides));
        assertTrue(sides.get(0).stream().noneMatch(entry -> entry.effectName().equals(PREFIX_CAPACITY.effectName())));
        assertEquals(List.of(), openSides(PREFIX_CAPACITY, PREFIX_DISSIPATION, SUFFIX_SHIELDS, SUFFIX_HULL));
    }

    private List<RolledModifier> savedWithRetired(ModifierSlot retiredSlot) {
        List<RolledModifier> modifiers = new ArrayList<>(TestItems.explicits(military, List.of(PREFIX_CAPACITY, SUFFIX_SHIELDS)));
        modifiers.add(retiredSlot == ModifierSlot.PREFIX ? 0 : modifiers.size(), RolledModifier.single(retiredSlot, RETIRED));
        return modifiers;
    }

    @Test
    void anEffectNoLongerInThePoolStillTakesUpTheSlotItWasSavedIn() {
        List<List<PoolEntry>> retiredSuffix = AffixLayout.openSides(military, savedWithRetired(ModifierSlot.SUFFIX));
        assertTrue(prefixesOpen(retiredSuffix));
        assertFalse(suffixesOpen(retiredSuffix), "a retired suffix still counts, so a third suffix must not be added");

        List<List<PoolEntry>> retiredPrefix = AffixLayout.openSides(military, savedWithRetired(ModifierSlot.PREFIX));
        assertFalse(prefixesOpen(retiredPrefix), "a retired prefix still counts");
        assertTrue(suffixesOpen(retiredPrefix));
    }

    @Test
    void newPrefixesGoAfterTheLastPrefixAndNewSuffixesGoLast() {
        List<RolledModifier> modifiers = TestItems.explicits(military, List.of(PREFIX_CAPACITY, SUFFIX_SHIELDS));

        assertEquals(1, AffixLayout.insertIndex(modifiers, ModifierSlot.PREFIX));
        assertEquals(2, AffixLayout.insertIndex(modifiers, ModifierSlot.SUFFIX));
        assertEquals(2, AffixLayout.insertIndex(savedWithRetired(ModifierSlot.PREFIX), ModifierSlot.PREFIX));
    }

    @Test
    void augmentingAnItemWithARetiredSuffixNeverAddsAThirdSuffix() {
        for (long seed = 0; seed < 200; seed++) {
            Item item = TestItems.withLines("socketable_" + seed, HullItemRows.MILITARY, seed,
                    List.of(PREFIX_CAPACITY, SUFFIX_SHIELDS, RETIRED));

            ItemCrafting.augment(item, new Random(seed), TagWeights.NONE);

            long suffixes = RolledModifier.lines(item.explicits()).stream().filter(effect -> TestItems.isSuffix(military, effect.effectName())).count();
            assertEquals(1, suffixes, RolledModifier.lines(item.explicits()).toString());
            assertEquals(4, RolledModifier.lines(item.explicits()).size());
        }
    }
}
