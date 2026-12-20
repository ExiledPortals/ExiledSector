package exiledsector.items.modifier;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemEffects;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.doctrine.DoctrineArchiveDefinition;
import exiledsector.items.doctrine.DoctrineBehaviour;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.TierRange;
import exiledsector.skills.radius.RadiusSize;
import exiledsector.skills.tags.TagWeights;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRollOddsTest {

    private static final double EXACT = 1e-9;

    private static ItemDefinition definition(List<PoolEntry> prefixes, List<PoolEntry> suffixes) {
        return TestItemDefinition.definition("odds", HullItemType.BRIDGE).name("Odds")
                .prefixes(prefixes.toArray(PoolEntry[]::new)).suffixes(suffixes.toArray(PoolEntry[]::new)).build();
    }

    @Test
    void eachModifierShowsItsShareOfItsOwnListsWeight() {
        ItemDefinition weighted = definition(
                List.of(PoolEntry.of(ModifierSlot.PREFIX, "P1", 1f, 2f, 1500f), PoolEntry.of(ModifierSlot.PREFIX, "P2", 1f, 2f, 500f)),
                List.of(PoolEntry.of(ModifierSlot.SUFFIX, "S1", 1f, 2f, 1f), PoolEntry.of(ModifierSlot.SUFFIX, "S2", 1f, 2f, 3f)));

        Map<String, Double> shares = ItemRollOdds.weightShares(weighted);

        assertEquals(List.of("P1", "P2", "S1", "S2"), List.copyOf(shares.keySet()));
        assertEquals(0.75, shares.get("P1"), EXACT);
        assertEquals(0.25, shares.get("P2"), EXACT);
        assertEquals(0.25, shares.get("S1"), EXACT);
        assertEquals(0.75, shares.get("S2"), EXACT);
    }

    private static DoctrineArchiveDefinition augmentingDoctrine(List<PoolEntry> pool, int minLines, int maxLines) {
        return new DoctrineArchiveDefinition("odds_doctrine", DoctrineBehaviour.AUGMENT, RadiusSize.LARGE, List.of(), List.of(), List.of(), pool,
                minLines, maxLines, null, null, null);
    }

    @Test
    void aDoctrineLineShowsTheChanceThatAnyOneNodeGetsIt() {
        List<PoolEntry> pool = List.of(PoolEntry.of(ModifierSlot.PREFIX, "D1", 1f, 2f, 3f), PoolEntry.of(ModifierSlot.PREFIX, "D2", 1f, 2f, 1f),
                PoolEntry.of(ModifierSlot.PREFIX, "D3", 1f, 2f, 0f));

        Map<String, Double> oneLine = augmentingDoctrine(pool, 1, 1).lineChances();
        assertEquals(List.of("D1", "D2", "D3"), List.copyOf(oneLine.keySet()));
        assertEquals(0.75, oneLine.get("D1"), EXACT);
        assertEquals(0.25, oneLine.get("D2"), EXACT);
        assertEquals(0.0, oneLine.get("D3"), EXACT);

        Map<String, Double> oneOrTwoLines = augmentingDoctrine(pool, 1, 2).lineChances();
        assertEquals(0.875, oneOrTwoLines.get("D1"), EXACT);
        assertEquals(0.625, oneOrTwoLines.get("D2"), EXACT);
        assertEquals(0.0, oneOrTwoLines.get("D3"), EXACT);

        List<PoolEntry> even = List.of(PoolEntry.of(ModifierSlot.PREFIX, "E1", 1f, 2f, 1f), PoolEntry.of(ModifierSlot.PREFIX, "E2", 1f, 2f, 1f),
                PoolEntry.of(ModifierSlot.PREFIX, "E3", 1f, 2f, 1f), PoolEntry.of(ModifierSlot.PREFIX, "E4", 1f, 2f, 1f));
        Map<String, Double> twoOfFour = augmentingDoctrine(even, 2, 2).lineChances();
        twoOfFour.values().forEach(chance -> assertEquals(0.5, chance, EXACT));
        Map<String, Double> moreLinesThanEntries = augmentingDoctrine(even, 5, 6).lineChances();
        moreLinesThanEntries.values().forEach(chance -> assertEquals(1.0, chance, EXACT));
    }

    private static PoolEntry tagged(String id, float weight, String... tags) {
        return new PoolEntry(new Modifier(id, ModifierSlot.PREFIX, List.of(ModifierLine.range(id, 1f, 2f)), Set.of(tags), false), weight);
    }

    @Test
    void shownOddsFollowTheTagBiasThroughParentTags() {
        ItemDefinition definition = definition(List.of(tagged("BALLISTIC", 1f, "ballistic"), tagged("ARMOUR", 1f, "armour")), List.of());
        TagWeights moreWeapons = TagWeights.NONE.with(Map.of("weapon", 3f));

        Map<String, Double> shares = ItemRollOdds.weightShares(definition, TierRange.NO_TIER, moreWeapons);

        assertEquals(0.75, shares.get("BALLISTIC"), EXACT);
        assertEquals(0.25, shares.get("ARMOUR"), EXACT);
    }

    @Test
    void doctrineLineChancesFollowTheTagBias() {
        List<PoolEntry> pool = List.of(tagged("FLUX", 1f, "flux"), tagged("HULL", 1f, "hull"));
        TagWeights noFlux = TagWeights.NONE.with(Map.of("flux", 0f));

        Map<String, Double> chances = augmentingDoctrine(pool, 1, 1).lineChances(noFlux);

        assertEquals(0.0, chances.get("FLUX"), EXACT);
        assertEquals(1.0, chances.get("HULL"), EXACT);
    }

    @Test
    void aRangeIsWrittenFromWeakestToStrongest() {
        String range = new RolledLine("HULL_MULT", 6f).rangeDescription(ItemEffects.SKILL_EFFECTS, PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", 4f, 6f, 1f).line()).plain();
        String fixed = new RolledLine("HULL_MULT", 5f).rangeDescription(ItemEffects.SKILL_EFFECTS, PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", 5f, 5f, 1f).line()).plain();
        String scaled = new RolledLine("ARMOR_FLAT", 5f).rangeDescription(ItemEffects.SKILL_EFFECTS, ModifierLine.perHullSize("ARMOR_FLAT", List.of(5f, 10f, 15f, 20f)))
                .plain();

        assertTrue(range.contains("4 to 6%"), range);
        assertTrue(fixed.contains("5%") && !fixed.contains(" to "), fixed);
        assertTrue(scaled.contains("5/10/15/20"), scaled);

        String twoValues = new RolledLine("VOLATILE_FLUX_RATE_OF_FIRE_PERCENT", 13f)
                .rangeDescription(ItemEffects.SKILL_EFFECTS, PoolEntry.of(ModifierSlot.PREFIX, "VOLATILE_FLUX_RATE_OF_FIRE_PERCENT", 5f, 13f, 1f).line()).plain();
        assertEquals(2, twoValues.chars().filter(character -> character == '(').count(), twoValues);
        String untaggedBefore = new RolledLine("BALLISTIC_WEAPON_PIERCE_CHANCE_PERCENT", 9f)
                .rangeDescription(ItemEffects.SKILL_EFFECTS, PoolEntry.of(ModifierSlot.PREFIX, "BALLISTIC_WEAPON_PIERCE_CHANCE_PERCENT", 5f, 9f, 1f).line()).plain();
        assertTrue(untaggedBefore.contains("5 to 9%"), untaggedBefore);
    }
}
