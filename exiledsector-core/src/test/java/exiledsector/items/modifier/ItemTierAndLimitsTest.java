package exiledsector.items.modifier;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.ScaleContext;
import exiledsector.modifiers.TierRange;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTierAndLimitsTest {

    private static final PoolEntry CAPACITY = PoolEntry.of(ModifierSlot.PREFIX, "FLUX_CAPACITY_MULT", 4f, 6f, 1f);
    private static final PoolEntry DISSIPATION = PoolEntry.of(ModifierSlot.PREFIX, "FLUX_DISSIPATION_MULT", 4f, 6f, 2f);
    private static final PoolEntry BEAMS = PoolEntry.of(ModifierSlot.PREFIX, "BEAM_WEAPON_DAMAGE_PERCENT", 10f, 15f, 1f);
    private static final PoolEntry HULL = PoolEntry.of(ModifierSlot.SUFFIX, "HULL_MULT", 4f, 6f, 1f);
    private static final PoolEntry ARMOR = PoolEntry.of(ModifierSlot.SUFFIX, "ARMOR_PERCENT", 6f, 9f, 1f);
    private static final PoolEntry SHIELDS = PoolEntry.of(ModifierSlot.SUFFIX, "SHIELD_DAMAGE_TAKEN_MULT", -15f, -10f, 1f);
    private static final PoolEntry GATED_BEAMS = new PoolEntry(BEAMS.modifier(), BEAMS.weight(), TierRange.atLeast(5));
    private static final String GATED_EFFECT = "BEAM_WEAPON_DAMAGE_PERCENT";

    private static final ItemDefinition UNGATED = TestItemDefinition.definition("chip", HullItemType.SUBROUTINE).name("Chip")
            .prefixes(CAPACITY, DISSIPATION, BEAMS).suffixes(HULL, ARMOR, SHIELDS).build();
    private static final ItemDefinition GATED = TestItemDefinition.definition("chip", HullItemType.SUBROUTINE).name("Chip")
            .prefixes(CAPACITY, DISSIPATION, GATED_BEAMS).suffixes(HULL, ARMOR, SHIELDS).build();

    private static boolean rollsGatedEffect(List<RolledModifier> modifiers) {
        return RolledModifier.lines(modifiers).stream().anyMatch(line -> line.effectName().equals(GATED_EFFECT));
    }

    @Test
    void poolEntriesAllowEveryTierUnlessGiven() {
        assertSame(TierRange.ANY, CAPACITY.tiers());
        assertEquals(CAPACITY, new PoolEntry(CAPACITY.modifier(), CAPACITY.weight(), null));
        assertTrue(GATED_BEAMS.rollsAtTier(TierRange.NO_TIER));
        assertFalse(GATED_BEAMS.rollsAtTier(4));
        assertTrue(GATED_BEAMS.rollsAtTier(5));
    }

    @Test
    void rollingWithoutATierIgnoresTheTierGates() {
        for (long seed = 0; seed < 300; seed++) {
            assertEquals(ItemRoller.roll(UNGATED, seed), ItemRoller.roll(GATED, seed), "seed " + seed);
            assertEquals(ItemRoller.roll(UNGATED, seed), ItemRoller.roll(UNGATED, seed, ItemRoll.atTier(9)), "seed " + seed);
        }
    }

    @Test
    void rollingAtATierLeavesOutEntriesGatedAboveIt() {
        boolean gatedRolledAtFive = false;
        for (long seed = 0; seed < 300; seed++) {
            assertFalse(rollsGatedEffect(ItemRoller.roll(GATED, seed, ItemRoll.atTier(4))), "seed " + seed);
            gatedRolledAtFive |= rollsGatedEffect(ItemRoller.roll(GATED, seed, ItemRoll.atTier(5)));
        }
        assertTrue(gatedRolledAtFive);
    }

    @Test
    void augmentingAtATierOffersOnlyEntriesAllowedThere() {
        List<RolledModifier> none = List.of();

        assertEquals(3, AffixLayout.openSides(GATED, none).get(0).size());
        assertEquals(2, AffixLayout.openSides(GATED, none, 4).get(0).size());
        assertEquals(3, AffixLayout.openSides(GATED, none, 5).get(0).size());
    }

    @Test
    void shipItemsHaveNoTierAndScaleByHullSizeOnly() {
        ItemDefinitions.register(List.of(UNGATED));
        Item item = new ItemStore().add(UNGATED, 3L);

        assertEquals(TierRange.NO_TIER, item.tier());
        assertSame(ScaleContext.ofHullSize(HullSize.CRUISER), item.scaleContext(HullSize.CRUISER));
        assertSame(ScaleContext.NONE, item.scaleContext(null));
    }

    @Test
    void typesWithoutTheirOwnLimitsUseTheDefaultLimits() {
        assertSame(AffixLayout.DEFAULT_LIMITS, AffixLayout.limits(UNGATED));
        assertSame(AffixLayout.DEFAULT_LIMITS, AffixLayout.limits(TestItemDefinition.definition("plate", HullItemType.ARMOR_PLATING).build()));
        assertSame(AffixLayout.DEFAULT_LIMITS, AffixLayout.limits(null));
    }

    @Test
    void aTypeCanCarryMoreModifiersWithItsOwnLimits() {
        AffixLayout.Limits wide = new AffixLayout.Limits(3, 6, 3, List.of(0f, 0f, 0f, 0f, 0f));
        ItemTypes.register(new BasicItemTypeSupport(List.of(HullItemType.SUBROUTINE), Item.class, "test.Subroutine", null, null) {
            @Override
            public AffixLayout.Limits affixLimits(ItemDefinition definition) {
                return wide;
            }
        });

        assertEquals(ItemRarity.COMMON, AffixLayout.rarityFor(UNGATED, 3));
        assertEquals(ItemRarity.RARE, AffixLayout.rarityFor(UNGATED, 4));
        Set<Integer> counts = new HashSet<>();
        for (long seed = 0; seed < 50; seed++) {
            List<RolledModifier> rolled = ItemRoller.roll(UNGATED, seed);
            counts.add(rolled.size());
            assertEquals(3, rolled.stream().filter(modifier -> modifier.slot() == ModifierSlot.PREFIX).count());
        }
        assertEquals(Set.of(6), counts);
        assertEquals(2, AffixLayout.openSides(UNGATED, ItemRoller.roll(UNGATED, 1L).subList(0, 2)).size());
        assertSame(wide, AffixLayout.limits(UNGATED));
    }

    @Test
    void limitsNeedAChanceForEveryCountBelowTheMaximum() {
        assertThrows(IllegalArgumentException.class, () -> new AffixLayout.Limits(2, 4, 2, List.of(0.5f)));
        assertThrows(IllegalArgumentException.class, () -> new AffixLayout.Limits(5, 4, 2, List.of(0.1f, 0.1f, 0.1f)));
        assertThrows(IllegalArgumentException.class, () -> new AffixLayout.Limits(2, 4, 0, List.of(0.1f, 0.1f, 0.1f)));
    }
}
