package exiledsector.items.modifier;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LuckyRollsTest {

    private static final String PLATE = "lucky_plate";
    private static final String EMITTER = "lucky_emitter";
    private static final String HYBRID = "lucky_hybrid";
    private static final String FIXED = "lucky_fixed";
    private static final String RELIC = "lucky_relic";
    private static final String HULL_EFFECT = "HULL_PERCENT";
    private static final float LOWEST_HULL_ROLL = 1f;
    private static final float HIGHEST_HULL_ROLL = 100f;
    private static final float LOWEST_SHIELD_ROLL = -100f;
    private static final float HIGHEST_SHIELD_ROLL = -1f;
    private static final int DROPS = 2000;
    private static final long SEEDS = 200L;

    @BeforeEach
    void setUp() throws Exception {
        PoolEntry hull = PoolEntry.of(ModifierSlot.PREFIX, HULL_EFFECT, LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, 1f);
        PoolEntry shield = PoolEntry.of(ModifierSlot.SUFFIX, "SHIELD_DAMAGE_TAKEN_MULT", LOWEST_SHIELD_ROLL, HIGHEST_SHIELD_ROLL, 1f);
        ItemDefinitions.register(List.of(
                plate(PLATE).prefixes(hull).build(),
                plate(EMITTER).suffixes(shield).build(),
                plate(HYBRID).prefixes(hull).suffixes(shield).build(),
                plate(FIXED).prefixes(PoolEntry.of(ModifierSlot.PREFIX, HULL_EFFECT, 5f, 5f, 1f)).build(),
                plate(RELIC).unique().uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, HULL_EFFECT, LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, 1f)).build()));
        TestImplicits.loadSections(new JSONArray().put(new JSONObject().put("section", "armor_plating")
                .put("implicits", "ARMOR_PERCENT:" + (int) LOWEST_HULL_ROLL + ":" + (int) HIGHEST_HULL_ROLL)));
    }

    private static TestItemDefinition plate(String id) {
        return TestItemDefinition.definition(id, HullItemType.ARMOR_PLATING);
    }

    private static ItemData dropped(String definitionId, long seed, int modifierCount) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), seed, ItemRoll.withModifierCount(modifierCount));
    }

    private static ItemData withLuck(ItemData item, Luck luck) {
        return LuckyRolls.withLuck(item, luck, rolled -> false);
    }

    private static ItemData withLuckyModifiers(ItemData item, int luckyModifiers) {
        return withLuck(item, new Luck(luckyModifiers, false, false, Luck.BASE_ROLLS));
    }

    private static ItemData withLuckyModifier(ItemData item) {
        return withLuckyModifiers(item, 1);
    }

    private static ItemData withLuckyImplicits(ItemData item) {
        return withLuck(item, new Luck(0, false, true, Luck.BASE_ROLLS));
    }

    private static float magnitude(ItemData item, int modifier) {
        return item.explicits().get(modifier).lines().get(0).magnitude();
    }

    private static float firstModifier(ItemData item) {
        return magnitude(item, 0);
    }

    private static float firstImplicit(ItemData item) {
        return item.preview().implicits().get(0).lines().get(0).magnitude();
    }

    private static boolean isHullModifier(RolledModifier rolled) {
        return rolled.lines().stream().anyMatch(line -> line.effectName().equals(HULL_EFFECT));
    }

    private static double bestOfRollsMean(float lowest, float highest, int rolls, boolean higherIsBetter) {
        double reach = (highest - lowest) * rolls / (rolls + 1.0);
        return higherIsBetter ? lowest + reach : highest - reach;
    }

    static Stream<Arguments> averageRolls() {
        UnaryOperator<ItemData> unchanged = UnaryOperator.identity();
        ToDoubleFunction<ItemData> modifier = LuckyRollsTest::firstModifier;
        ToDoubleFunction<ItemData> implicit = LuckyRollsTest::firstImplicit;
        return Stream.of(
                Arguments.of("an unlucky modifier", PLATE, unchanged, unchanged, modifier, true,
                        bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, 1, true)),
                Arguments.of("a lucky modifier keeps the better of two rolls", PLATE, (UnaryOperator<ItemData>) LuckyRollsTest::withLuckyModifier,
                        unchanged, modifier, true, bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, Luck.BASE_ROLLS, true)),
                Arguments.of("a lucky modifier where less is better keeps the lower roll", EMITTER,
                        (UnaryOperator<ItemData>) LuckyRollsTest::withLuckyModifier, unchanged, modifier, false,
                        bestOfRollsMean(LOWEST_SHIELD_ROLL, HIGHEST_SHIELD_ROLL, Luck.BASE_ROLLS, false)),
                Arguments.of("four rolls keep the best of them all", PLATE,
                        (UnaryOperator<ItemData>) item -> withLuck(item, new Luck(1, false, false, 4)),
                        (UnaryOperator<ItemData>) LuckyRollsTest::withLuckyModifier, modifier, true,
                        bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, 4, true)),
                Arguments.of("a chosen modifier is lucky", PLATE,
                        (UnaryOperator<ItemData>) item -> LuckyRolls.withLuckyModifiers(item, rolled -> true, Luck.BASE_ROLLS),
                        unchanged, modifier, true, bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, Luck.BASE_ROLLS, true)),
                Arguments.of("an unlucky implicit", PLATE, unchanged, unchanged, implicit, true,
                        bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, 1, true)),
                Arguments.of("a lucky implicit keeps the better of two rolls", PLATE, (UnaryOperator<ItemData>) LuckyRollsTest::withLuckyImplicits,
                        unchanged, implicit, true, bestOfRollsMean(LOWEST_HULL_ROLL, HIGHEST_HULL_ROLL, Luck.BASE_ROLLS, true)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("averageRolls")
    void luckyRollsKeepTheBestOfTheirRolls(String label, String definitionId, UnaryOperator<ItemData> luck, UnaryOperator<ItemData> comparedWith,
                                           ToDoubleFunction<ItemData> read, boolean higherIsBetter, double expectedMean) {
        double total = 0.0;
        for (long seed = 0L; seed < DROPS; seed++) {
            ItemData item = dropped(definitionId, seed, 1);
            double rolled = read.applyAsDouble(luck.apply(item));
            double compared = read.applyAsDouble(comparedWith.apply(item));
            assertTrue(higherIsBetter ? rolled >= compared : rolled <= compared, "seed " + seed);
            total += rolled;
        }
        assertEquals(expectedMean, total / DROPS, 3.0);
    }

    @Test
    void onlyOneModifierRollsAgainAndEitherCanBeTheOne() {
        int[] changedPerModifier = new int[2];
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = withLuckyModifier(item);
            int differing = 0;
            for (int modifier = 0; modifier < 2; modifier++) {
                boolean changed = !item.explicits().get(modifier).equals(lucky.explicits().get(modifier));
                differing += changed ? 1 : 0;
                changedPerModifier[modifier] += changed ? 1 : 0;
            }
            assertTrue(differing <= 1);
            assertEquals(item.frozenName(), lucky.frozenName());
        }
        assertTrue(changedPerModifier[0] > 25 && changedPerModifier[1] > 25,
                "changed " + changedPerModifier[0] + " and " + changedPerModifier[1]);
    }

    @Test
    void theRollIsTheSameForTheSameDropAndNeverStacks() {
        for (long seed = 0L; seed < 50L; seed++) {
            ItemData lucky = withLuckyModifier(dropped(HYBRID, seed, 2));

            assertEquals(lucky, withLuckyModifier(dropped(HYBRID, seed, 2)));
            assertEquals(lucky, withLuckyModifier(lucky));
        }
    }

    @Test
    void uniquesGetALuckyRollToo() {
        int changed = 0;
        for (long seed = 0L; seed < 50L; seed++) {
            ItemData item = dropped(RELIC, seed, 1);
            changed += item.equals(withLuckyModifier(item)) ? 0 : 1;
        }
        assertTrue(changed > 0);
    }

    @Test
    void twoLuckyModifiersRollAgainOnDifferentModifiers() {
        int bothChanged = 0;
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = withLuckyModifiers(item, 2);
            boolean prefixChanged = !item.explicits().get(0).equals(lucky.explicits().get(0));
            boolean suffixChanged = !item.explicits().get(1).equals(lucky.explicits().get(1));
            bothChanged += prefixChanged && suffixChanged ? 1 : 0;
            assertEquals(lucky, withLuckyModifiers(lucky, 2));
        }
        assertTrue(bothChanged > 25, "both changed on " + bothChanged + " drops");
    }

    @Test
    void moreLuckyModifiersThanTheItemHasRollsEachOfItsModifiersOnce() {
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);

            assertEquals(withLuckyModifiers(item, 2), withLuckyModifiers(item, 5));
        }
    }

    @Test
    void aModifierThatIsAlreadyLuckyLeavesTheLuckyRollToAnother() {
        int otherChanged = 0;
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            RolledModifier alreadyLucky = item.explicits().get(0);

            ItemData lucky = LuckyRolls.withLuck(item, new Luck(1, false, false, Luck.BASE_ROLLS), alreadyLucky::equals);

            assertEquals(alreadyLucky, lucky.explicits().get(0));
            otherChanged += item.explicits().get(1).equals(lucky.explicits().get(1)) ? 0 : 1;
        }
        assertTrue(otherChanged > SEEDS / 4, "other changed " + otherChanged);
    }

    @Test
    void everyModifierIsLuckyWhenTheWholeItemIs() {
        Luck everyModifier = new Luck(0, true, false, Luck.BASE_ROLLS);
        int bothChanged = 0;
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = withLuck(item, everyModifier);
            assertTrue(magnitude(lucky, 0) >= magnitude(item, 0));
            assertTrue(magnitude(lucky, 1) <= magnitude(item, 1));
            bothChanged += !item.explicits().get(0).equals(lucky.explicits().get(0)) && !item.explicits().get(1).equals(lucky.explicits().get(1)) ? 1 : 0;
        }
        assertTrue(bothChanged > 25, "both changed on " + bothChanged + " drops");
    }

    @Test
    void onlyTheChosenModifiersRollAgainKeepingTheBetter() {
        int changed = 0;
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            String hullId = item.explicits().stream().filter(LuckyRollsTest::isHullModifier).findFirst().orElseThrow().modifierId();
            ItemData lucky = LuckyRolls.withLuckyModifiers(item, rolled -> rolled.modifierId().equals(hullId), Luck.BASE_ROLLS);
            for (int modifier = 0; modifier < 2; modifier++) {
                RolledModifier before = item.explicits().get(modifier);
                RolledModifier after = lucky.explicits().get(modifier);
                if (isHullModifier(before)) {
                    assertTrue(after.lines().get(0).magnitude() >= before.lines().get(0).magnitude());
                    changed += before.equals(after) ? 0 : 1;
                } else {
                    assertEquals(before, after);
                }
            }
            assertEquals(item.frozenName(), lucky.frozenName());
        }
        assertTrue(changed > 25, "changed " + changed);
    }

    @Test
    void chosenLuckyModifiersRollTheSameForTheSameDropAndLeaveOtherItemsAlone() {
        ItemData item = dropped(HYBRID, 7L, 2);
        ItemData lucky = LuckyRolls.withLuckyModifiers(item, rolled -> true, Luck.BASE_ROLLS);

        assertEquals(lucky, LuckyRolls.withLuckyModifiers(dropped(HYBRID, 7L, 2), rolled -> true, Luck.BASE_ROLLS));
        assertSame(item, LuckyRolls.withLuckyModifiers(item, rolled -> false, Luck.BASE_ROLLS));
        assertNull(LuckyRolls.withLuckyModifiers(null, rolled -> true, Luck.BASE_ROLLS));
    }

    @Test
    void luckyImplicitsLeaveTheModifiersAloneAndNeverStack() {
        for (long seed = 0L; seed < SEEDS; seed++) {
            ItemData item = dropped(PLATE, seed, 1);
            ItemData luckyItem = withLuckyImplicits(item);

            assertEquals(item.explicits(), luckyItem.explicits());
            assertEquals(luckyItem, withLuckyImplicits(luckyItem));
        }
    }

    @Test
    void noLuckLeavesTheItemAsItIs() {
        ItemData plate = dropped(PLATE, 3L, 1);

        assertSame(plate, LuckyRolls.withLuck(plate, Luck.NONE, rolled -> false));
        assertSame(plate, LuckyRolls.withLuck(plate, null, rolled -> false));
        assertSame(plate, LuckyRolls.withLuckyModifiers(plate, null, 4));
        assertSame(plate, withLuckyModifiers(plate, 0));
        assertSame(plate, withLuckyModifiers(plate, -1));
    }

    @Test
    void fixedImmutableAndOverchargedModifiersAreLeftAlone() {
        ItemData fixed = dropped(FIXED, 3L, 1);
        ItemData plate = dropped(PLATE, 3L, 1);
        ItemData immutable = new ItemData(plate.definitionId(), plate.seed(), List.of(plate.explicits().get(0).asImmutable()),
                plate.frozenName(), plate.traits());
        RolledModifier rolled = plate.explicits().get(0);
        ItemData overcharged = new ItemData(plate.definitionId(), plate.seed(), List.of(rolled.overchargedWith(rolled.lines())),
                plate.frozenName(), plate.traits());

        assertSame(fixed, withLuckyModifier(fixed));
        assertSame(immutable, withLuckyModifier(immutable));
        assertSame(overcharged, withLuckyModifier(overcharged));
        assertNull(withLuckyModifier(null));
    }
}
