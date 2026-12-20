package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemReforging;
import exiledsector.TestCsv;
import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.ItemCorruption;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static exiledsector.items.weapon.UnlockedWeaponPools.BASE_WEAPON;
import static exiledsector.items.weapon.UnlockedWeaponPools.OTHER_BASE_WEAPON;
import static exiledsector.items.weapon.UnlockedWeaponPools.OTHER_UNIQUE;
import static exiledsector.items.weapon.UnlockedWeaponPools.UNIQUE;
import static exiledsector.items.weapon.UnlockedWeaponPools.prefix;
import static exiledsector.items.weapon.UnlockedWeaponPools.suffix;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedWeaponCorruptionTest {

    private static final Predicate<ItemDefinition> ANY_UNIQUE = definition -> true;
    private static final int ROLLS = 300;
    private static final String IMPLICIT_ID = "TEST_WEAPON_CORRUPTION_IMPLICIT";

    private final ItemStore store = new ItemStore();

    @BeforeEach
    void installWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon(BASE_WEAPON).build(), TestWeaponSpec.weapon(OTHER_BASE_WEAPON).build());
        UnlockedWeaponPools.install();
        UnlockedWeapons.extendNanoswarms();
    }

    private UnlockedWeapon common(String weaponUid, RolledModifier... modifiers) {
        return UnlockedWeaponPools.weapon(store, UnlockedWeaponDefinitions.COMMON_ID, weaponUid, modifiers);
    }

    private UnlockedWeapon rare(String weaponUid, RolledModifier... modifiers) {
        return UnlockedWeaponPools.weapon(store, UnlockedWeaponDefinitions.RARE_ID, weaponUid, modifiers);
    }

    private UnlockedWeapon unique(String definitionId, String weaponUid) {
        return UnlockedWeaponPools.weapon(store, definitionId, weaponUid);
    }

    private Set<CorruptionOutcome> singleCorruptionOutcomes() {
        Set<CorruptionOutcome> seen = EnumSet.noneOf(CorruptionOutcome.class);
        for (int seed = 0; seed < ROLLS; seed++) {
            Item corrupted = ItemCorruption.corrupt(store, common("c" + seed, prefix(0)), new Random(seed), ANY_UNIQUE);
            seen.add(corrupted.corruption());
        }
        return seen;
    }

    private Set<CorruptionOutcome> twiceCorruptionOutcomes(String definitionId) {
        Set<CorruptionOutcome> seen = EnumSet.noneOf(CorruptionOutcome.class);
        for (int seed = 0; seed < ROLLS; seed++) {
            UnlockedWeapon weapon = definitionId.equals(UnlockedWeaponDefinitions.COMMON_ID) ? common("t" + seed, prefix(0))
                    : unique(definitionId, "t" + seed);
            weapon.corrupt(CorruptionOutcome.NOTHING);
            ItemCorruption.Result result = ItemCorruption.twiceCorrupt(store, weapon, new Random(seed), ANY_UNIQUE);
            seen.add(result.outcome());
        }
        return seen;
    }

    @Test
    void singleCorruptionRollsTheWeaponOutcomesAndTheImplicitDropsOutWhileThePoolIsEmpty() {
        assertEquals(EnumSet.of(CorruptionOutcome.NOTHING, CorruptionOutcome.VALUES_RANDOMISED, CorruptionOutcome.MODIFIERS_RANDOMISED,
                CorruptionOutcome.BECAME_RARE), singleCorruptionOutcomes());
    }

    @Test
    void aFilledImplicitPoolAddsWeaponImplicits() throws Exception {
        ItemModifiers.register(new JSONArray().put(HullItemRows.modifierRow(IMPLICIT_ID, ModifierSlot.IMPLICIT.id(),
                "unlocked_weapon", UnlockedWeaponPools.IMPLICIT_LINE + ":2:4", "Test Implicit")));
        JSONArray poolRows = new JSONArray().put(new JSONObject().put(CorruptionImplicitPool.IMPLICIT_COLUMN, "@" + IMPLICIT_ID).put("first_tier", "1"));
        TestCsv.load(CorruptionImplicitPool.IMPLICIT_COLUMN, UnlockedWeaponImplicits.DATA_PATH, poolRows, UnlockedWeaponImplicits::load);

        assertTrue(singleCorruptionOutcomes().contains(CorruptionOutcome.IMPLICIT_ADDED));
        Item withImplicit = store.owned().stream().filter(item -> item.corruption() == CorruptionOutcome.IMPLICIT_ADDED).findFirst().orElseThrow();
        assertEquals(1, withImplicit.implicits().size());
        assertNotNull(withImplicit.implicitModifier(withImplicit.implicits().get(0).modifierId()));
    }

    @Test
    void twiceCorruptionRollsEveryHullOutcomeIncludingBecomingUnique() {
        assertEquals(EnumSet.of(CorruptionOutcome.DESTROYED, CorruptionOutcome.VALUES_RANDOMISED, CorruptionOutcome.BECAME_RARE,
                CorruptionOutcome.BECAME_UNIQUE), twiceCorruptionOutcomes(UnlockedWeaponDefinitions.COMMON_ID));
    }

    @Test
    void becomingUniqueGivesItsOddsAwayWhenTheBaseWeaponHasNoUnique() {
        UnlockedWeaponPools.withoutUniques();

        assertFalse(twiceCorruptionOutcomes(UnlockedWeaponDefinitions.COMMON_ID).contains(CorruptionOutcome.BECAME_UNIQUE));
        assertNull(UnlockedItemReforging.becomeUnique(store, common("aaa", prefix(0)), new Random(1L), ANY_UNIQUE));
    }

    @Test
    void becomingUniqueOnlyPicksAllowedUniquesOfTheSameBaseWeapon() {
        UnlockedWeapon foreign = unique(UnlockedWeaponPools.FOREIGN_UNIQUE, "aaa");
        assertNull(UnlockedItemReforging.becomeUnique(store, foreign, new Random(1L), ANY_UNIQUE));
        assertNull(UnlockedItemReforging.becomeUnique(store, common("bbb", prefix(0)), new Random(1L), definition -> false));

        UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeUnique(store, unique(UNIQUE, "ccc"), new Random(1L), ANY_UNIQUE);

        assertEquals(OTHER_UNIQUE, became.definitionId());
        assertEquals(BASE_WEAPON, became.baseWeaponId());
        assertEquals("ccc", became.weaponUid());
        assertSame(became, store.find(became.id()));
    }

    @Test
    void aCommonBecomesRareWithTwoMoreModifiers() {
        UnlockedWeapon weapon = common("aaa", prefix(0));

        UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeRare(store, weapon, new Random(1L));

        assertEquals(UnlockedWeaponDefinitions.RARE_ID, became.definitionId());
        assertEquals(ItemRarity.RARE, became.rarity());
        assertEquals(3, became.explicits().size());
        assertTrue(became.explicits().contains(prefix(0)));
        assertEquals("aaa", became.weaponUid());
        assertSame(became, store.find(weapon.id()));
    }

    @Test
    void aRareBecomesCommonKeepingOnePrefixAndOneSuffix() {
        UnlockedWeapon weapon = rare("aaa", prefix(0), prefix(1), suffix(0), suffix(1));

        UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeRare(store, weapon, new Random(1L));

        assertEquals(UnlockedWeaponDefinitions.COMMON_ID, became.definitionId());
        assertEquals(ItemRarity.COMMON, became.rarity());
        assertEquals(List.of(ModifierSlot.PREFIX, ModifierSlot.SUFFIX), became.explicits().stream().map(RolledModifier::slot).toList());
    }

    @Test
    void aRareRecordHoldingTwoModifiersIsCommonAndBecomesRareWithFour() {
        UnlockedWeapon weapon = rare("aaa", prefix(0), prefix(1));
        assertEquals(ItemRarity.COMMON, weapon.rarity());

        UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeRare(store, weapon, new Random(1L));

        assertEquals(ItemRarity.RARE, became.rarity());
        assertEquals(4, became.explicits().size());
        assertTrue(became.explicits().containsAll(List.of(prefix(0), prefix(1))));
    }

    @Test
    void aUniqueBecomesARareOfTheSameBaseWeaponWithThreeOrFourModifiers() {
        for (int seed = 0; seed < 20; seed++) {
            UnlockedWeapon weapon = unique(UNIQUE, "u" + seed);

            UnlockedWeapon became = (UnlockedWeapon) UnlockedItemReforging.becomeRare(store, weapon, new Random(seed));

            assertEquals(UnlockedWeaponDefinitions.RARE_ID, became.definitionId());
            assertEquals(BASE_WEAPON, became.baseWeaponId());
            int modifierCount = became.explicits().size();
            assertTrue(modifierCount == 3 || modifierCount == 4, "rolled " + modifierCount);
        }
    }
}
