package exiledsector.items.modifier;

import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemKind;
import exiledsector.items.TestItemDefinition;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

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
    private static final int DROPS = 2000;

    @BeforeEach
    void setUp() {
        PoolEntry hull = PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 1f, 100f, 1f);
        PoolEntry shield = PoolEntry.of(ModifierSlot.SUFFIX, "SHIELD_DAMAGE_TAKEN_MULT", -100f, -1f, 1f);
        ItemDefinitions.register(List.of(
                plate(PLATE).prefixes(hull).build(),
                plate(EMITTER).suffixes(shield).build(),
                plate(HYBRID).prefixes(hull).suffixes(shield).build(),
                plate(FIXED).prefixes(PoolEntry.of(ModifierSlot.PREFIX, "HULL_PERCENT", 5f, 5f, 1f)).build(),
                plate(RELIC).unique().prefixes(hull).build()));
    }

    private static TestItemDefinition plate(String id) {
        return TestItemDefinition.definition(id, ItemKind.ARMOR_PLATING);
    }

    private static ItemData dropped(String definitionId, long seed, int modifierCount) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), seed, ItemRoll.withModifierCount(modifierCount));
    }

    private static ItemData withLuckyModifier(ItemData item) {
        return LuckyRolls.withLuck(item, new Luck(1, false, false, Luck.BASE_ROLLS), rolled -> false);
    }

    private static float magnitude(ItemData item, int modifier) {
        return item.explicits().get(modifier).lines().get(0).magnitude();
    }

    private static float averageRoll(String definitionId, boolean lucky) {
        float total = 0f;
        for (long seed = 0L; seed < DROPS; seed++) {
            ItemData item = dropped(definitionId, seed, 1);
            total += magnitude(lucky ? withLuckyModifier(item) : item, 0);
        }
        return total / DROPS;
    }

    @Test
    void aLuckyModifierKeepsTheBetterOfTwoRolls() {
        for (long seed = 0L; seed < 200L; seed++) {
            ItemData item = dropped(PLATE, seed, 1);
            assertTrue(magnitude(withLuckyModifier(item), 0) >= magnitude(item, 0));
        }
        assertEquals(50.5f, averageRoll(PLATE, false), 3f);
        assertEquals(67f, averageRoll(PLATE, true), 3f);
    }

    @Test
    void aModifierWhereLessIsBetterKeepsTheLowerRoll() {
        for (long seed = 0L; seed < 200L; seed++) {
            ItemData item = dropped(EMITTER, seed, 1);
            assertTrue(magnitude(withLuckyModifier(item), 0) <= magnitude(item, 0));
        }
        assertEquals(-67f, averageRoll(EMITTER, true), 3f);
    }

    @Test
    void onlyOneModifierRollsAgainAndEitherCanBeTheOne() {
        int[] changedPerModifier = new int[2];
        for (long seed = 0L; seed < 200L; seed++) {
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
    void moreRollsKeepTheBestOfThemAll() {
        float total = 0f;
        for (long seed = 0L; seed < DROPS; seed++) {
            ItemData item = dropped(PLATE, seed, 1);
            ItemData lucky = LuckyRolls.withLuck(item, new Luck(1, false, false, 4), rolled -> false);
            assertTrue(magnitude(lucky, 0) >= magnitude(withLuckyModifier(item), 0));
            total += magnitude(lucky, 0);
        }
        assertEquals(80.2f, total / DROPS, 3f);
    }

    @Test
    void twoLuckyModifiersRollAgainOnDifferentModifiers() {
        int bothChanged = 0;
        for (long seed = 0L; seed < 200L; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = LuckyRolls.withLuck(item, new Luck(2, false, false, Luck.BASE_ROLLS), rolled -> false);
            boolean prefixChanged = !item.explicits().get(0).equals(lucky.explicits().get(0));
            boolean suffixChanged = !item.explicits().get(1).equals(lucky.explicits().get(1));
            bothChanged += prefixChanged && suffixChanged ? 1 : 0;
            assertEquals(lucky, LuckyRolls.withLuck(lucky, new Luck(2, false, false, Luck.BASE_ROLLS), rolled -> false));
        }
        assertTrue(bothChanged > 25, "both changed on " + bothChanged + " drops");
    }

    @Test
    void everyModifierIsLuckyWhenTheWholeItemIs() {
        Luck everyModifier = new Luck(0, true, false, Luck.BASE_ROLLS);
        int bothChanged = 0;
        for (long seed = 0L; seed < 200L; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = LuckyRolls.withLuck(item, everyModifier, rolled -> false);
            assertTrue(magnitude(lucky, 0) >= magnitude(item, 0));
            assertTrue(magnitude(lucky, 1) <= magnitude(item, 1));
            bothChanged += !item.explicits().get(0).equals(lucky.explicits().get(0)) && !item.explicits().get(1).equals(lucky.explicits().get(1)) ? 1 : 0;
        }
        assertTrue(bothChanged > 25, "both changed on " + bothChanged + " drops");
    }

    @Test
    void aChosenModifierIsLuckyAndTheOthersAreLeftAlone() {
        int changed = 0;
        for (long seed = 0L; seed < 200L; seed++) {
            ItemData item = dropped(HYBRID, seed, 2);
            ItemData lucky = LuckyRolls.withLuckyModifiers(item,
                    rolled -> rolled.lines().get(0).effectName().equals("SHIELD_DAMAGE_TAKEN_MULT"), Luck.BASE_ROLLS);
            assertEquals(item.explicits().get(0), lucky.explicits().get(0));
            changed += item.explicits().get(1).equals(lucky.explicits().get(1)) ? 0 : 1;
        }
        assertTrue(changed > 50, "changed " + changed);
    }

    @Test
    void luckyImplicitsKeepTheBetterRollOfEachImplicit() throws Exception {
        TestImplicits.loadSections(new JSONArray().put(new JSONObject().put("section", "armor_plating").put("implicits", "ARMOR_PERCENT:1:100")));
        float plain = 0f;
        float lucky = 0f;
        for (long seed = 0L; seed < DROPS; seed++) {
            ItemData item = dropped(PLATE, seed, 1);
            ItemData luckyItem = LuckyRolls.withLuck(item, new Luck(0, false, true, Luck.BASE_ROLLS), rolled -> false);
            assertEquals(item.explicits(), luckyItem.explicits());
            assertEquals(luckyItem, LuckyRolls.withLuck(luckyItem, new Luck(0, false, true, Luck.BASE_ROLLS), rolled -> false));
            plain += implicitMagnitude(item);
            lucky += implicitMagnitude(luckyItem);
        }
        assertEquals(50.5f, plain / DROPS, 3f);
        assertEquals(67f, lucky / DROPS, 3f);
    }

    private static float implicitMagnitude(ItemData item) {
        return item.preview().implicits().get(0).lines().get(0).magnitude();
    }

    @Test
    void noLuckLeavesTheItemAsItIs() {
        ItemData plate = dropped(PLATE, 3L, 1);

        assertSame(plate, LuckyRolls.withLuck(plate, Luck.NONE, rolled -> false));
        assertSame(plate, LuckyRolls.withLuck(plate, null, rolled -> false));
        assertSame(plate, LuckyRolls.withLuckyModifiers(plate, null, 4));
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
