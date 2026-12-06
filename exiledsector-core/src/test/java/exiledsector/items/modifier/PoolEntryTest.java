package exiledsector.items.modifier;

import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.modifiers.ScaleContext;
import exiledsector.skills.tags.TagWeights;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoolEntryTest {

    private static PoolEntry range(float min, float max) {
        return PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", min, max, 1f);
    }

    @Test
    void everyWholeNumberInARangeIsEquallyLikelyIncludingTheEnds() {
        Random random = new Random(5);
        int[] counts = new int[3];
        for (int i = 0; i < 30000; i++) {
            counts[(int) range(4f, 6f).line().roll(random) - 4]++;
        }
        for (int count : counts) {
            assertEquals(1 / 3.0, count / 30000.0, 0.02);
        }
    }

    @Test
    void decimalRangesRollInStepsOfTheirFinestDecimalPlace() {
        Random random = new Random(5);
        Set<Float> seen = new TreeSet<>();
        for (int i = 0; i < 2000; i++) {
            float rolled = range(0.15f, 0.25f).line().roll(random);
            assertTrue(rolled >= 0.15f - 0.0001f && rolled <= 0.25f + 0.0001f, String.valueOf(rolled));
            seen.add(Math.round(rolled * 100f) / 100f);
        }
        assertEquals(11, seen.size());
        float halfStep = range(-12.5f, -11.5f).line().roll(random);
        assertTrue(halfStep >= -12.5f && halfStep <= -11.5f);
        assertEquals(halfStep, Math.round(halfStep * 10f) / 10f, 0.0001f);
    }

    @Test
    void theStepCountMatchesWhatARollCanLandOn() {
        assertEquals(3, range(4f, 6f).line().stepCount());
        assertEquals(11, range(0.15f, 0.25f).line().stepCount());
        assertEquals(3, range(0.01f, 0.03f).line().stepCount());
        assertEquals(6, range(4f, 4.5f).line().stepCount());
        assertEquals(11, range(-12.5f, -11.5f).line().stepCount());
        assertEquals(1, range(1f, 1f).line().stepCount());
    }

    @Test
    void decimalRangesThatStayBetweenTwoWholeNumbersCanStillVary() {
        assertTrue(range(0.15f, 0.25f).line().canVary());
        assertTrue(range(0.01f, 0.03f).line().canVary());
        assertTrue(range(1.5f, 2f).line().canVary());
        assertFalse(range(1f, 1f).line().canVary());
        assertFalse(range(-2.5f, -2.5f).line().canVary());
    }

    @Test
    void aFixedValueRollsToItselfAndStillDrawsFromTheRandomSoLaterRollsDoNotShift() {
        Random fixedRandom = new Random(9);
        Random referenceRandom = new Random(9);

        assertEquals(1f, range(1f, 1f).line().roll(fixedRandom));
        referenceRandom.nextInt(1);
        assertEquals(referenceRandom.nextInt(), fixedRandom.nextInt());
    }


    @Test
    void hullSizeEntriesAreFourFixedValuesThatNeverVary() {
        PoolEntry armor = PoolEntry.parse("ARMOR_FLAT:5/10/15/20:2", ModifierSlot.PREFIX, (ModifierScope) null);

        assertEquals(List.of(5f, 10f, 15f, 20f), armor.line().scaledValues());
        assertEquals(2f, armor.weight());
        assertFalse(armor.line().canVary());
        assertEquals(5f, armor.line().roll(new Random(1)));
        assertEquals(15f, armor.line().valueFor(3f, HullSize.CRUISER));
        assertEquals(3f, armor.line().valueFor(3f, HullSize.FIGHTER));
        assertTrue(armor.line().listsEveryValueFor(ScaleContext.ofHullSize(null)));
        assertFalse(armor.line().listsEveryValueFor(ScaleContext.ofHullSize(HullSize.CAPITAL_SHIP)));
        assertFalse(range(4f, 6f).line().listsEveryValueFor(ScaleContext.ofHullSize(null)));
        assertEquals(5f, range(4f, 6f).line().valueFor(5f, HullSize.CRUISER));
    }

    @Test
    void parsingOrdersTheBoundsAndDefaultsTheWeight() {
        assertEquals(PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", -15f, -10f, 1f), PoolEntry.parse("HULL_MULT:-10:-15", ModifierSlot.PREFIX, (ModifierScope) null));
        assertEquals(PoolEntry.of(ModifierSlot.PREFIX, "HULL_MULT", 4f, 6f, 2.5f), PoolEntry.parse("HULL_MULT:4:6:2.5", ModifierSlot.PREFIX, (ModifierScope) null));
        assertThrows(IllegalArgumentException.class, () -> PoolEntry.parse("HULL_MULT:4", ModifierSlot.PREFIX, (ModifierScope) null));
        assertThrows(IllegalArgumentException.class, () -> PoolEntry.parse("HULL_MULT:4:6:0", ModifierSlot.PREFIX, (ModifierScope) null));
        assertThrows(IllegalArgumentException.class, () -> PoolEntry.parse("ARMOR_FLAT:5/10/15", ModifierSlot.PREFIX, (ModifierScope) null));
    }

    @Test
    void tooltipRangesRunFromTheBoundNearestZero() {
        PoolEntry reduction = range(-15f, -10f);

        assertEquals(-10f, reduction.line().boundNearestZero());
        assertEquals(-15f, reduction.line().boundFarthestFromZero());
        assertEquals(4f, range(4f, 6f).line().boundNearestZero());
        assertEquals(6f, range(4f, 6f).line().boundFarthestFromZero());
    }

    @Test
    void aBiasOnAParentTagReachesModifiersWithItsChildTags() {
        PoolEntry ballistic = new PoolEntry(new Modifier("BALLISTIC_RANGE", ModifierSlot.PREFIX,
                List.of(ModifierLine.range("BALLISTIC_RANGE", 1f, 2f)), Set.of("ballistic"), false), 2f);
        PoolEntry tagless = new PoolEntry(new Modifier("TAGLESS", ModifierSlot.PREFIX,
                List.of(ModifierLine.range("TAGLESS", 1f, 2f)), Set.of(), true), 2f);
        TagWeights weaponBias = TagWeights.NONE.with(Map.of("weapon", 3f));

        assertEquals(6f, ballistic.biasedWeight(weaponBias));
        assertEquals(2f, tagless.biasedWeight(weaponBias));
        assertEquals(0f, ballistic.biasedWeight(TagWeights.NONE.with(Map.of("weapon", 0f))));
    }
}