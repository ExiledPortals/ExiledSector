package exiledsector.items.modifier;

import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorruptionTierTest {

    @Test
    void raisedTiersScaleTheBaseRangeAndRoundAwayFromZero() {
        Modifier base = new Modifier("CR_IMPLICIT", ModifierSlot.IMPLICIT,
                List.of(ModifierLine.range("CR_RECOVERY_RATE_PERCENT", 3f, 7f), ModifierLine.range("SENSOR_PROFILE_PERCENT", -13f, -7f)));

        Modifier second = CorruptionTier.SECOND.scaledFrom(CorruptionTier.FIRST, base);
        Modifier third = CorruptionTier.THIRD.scaledFrom(CorruptionTier.FIRST, base);

        assertSame(base, CorruptionTier.FIRST.scaledFrom(CorruptionTier.FIRST, base));
        assertEquals("CR_IMPLICIT_TIER_2", second.id());
        assertEquals("CR_IMPLICIT_TIER_3", third.id());
        assertGrowsAwayFromZero(base, second);
        assertGrowsAwayFromZero(second, third);
        assertEquals(ModifierSlot.IMPLICIT, second.slot());
        assertEquals("tier_2", CorruptionTier.SECOND.overrideColumn());
    }

    @Test
    void aRowStartingAtTierTwoScalesItsTierThreeFromTheTierTwoValues() {
        Modifier base = new Modifier("AURA_IMPLICIT", ModifierSlot.IMPLICIT, List.of(ModifierLine.range("AURA_AREA_OF_EFFECT_PERCENT", 6f, 12f)));

        assertSame(base, CorruptionTier.SECOND.scaledFrom(CorruptionTier.SECOND, base));
        Modifier thirdFromSecond = CorruptionTier.THIRD.scaledFrom(CorruptionTier.SECOND, base);
        assertGrowsAwayFromZero(base, thirdFromSecond);
        assertGrowsAwayFromZero(thirdFromSecond, CorruptionTier.THIRD.scaledFrom(CorruptionTier.FIRST, base));
        assertEquals(List.of(CorruptionTier.SECOND, CorruptionTier.THIRD), CorruptionTier.FIRST.above());
        assertEquals(List.of(), CorruptionTier.THIRD.above());
    }

    @Test
    void aBlankFirstTierMeansTierOneAndAnUnknownOneIsRejected() {
        assertEquals(CorruptionTier.FIRST, CorruptionTier.byNumberOrNull(""));
        assertEquals(CorruptionTier.SECOND, CorruptionTier.byNumberOrNull(" 2 "));
        assertEquals(CorruptionTier.THIRD, CorruptionTier.byNumberOrNull("3"));
        assertNull(CorruptionTier.byNumberOrNull("4"));
        assertNull(CorruptionTier.byNumberOrNull("two"));
    }

    @Test
    void scalingRoundsAwayFromZeroKeepsTheLinesPrecisionAndScalesHullSizeValues() {
        assertEquals(ModifierLine.range("CR_RECOVERY_RATE_PERCENT", 5f, 11f), ModifierLine.range("CR_RECOVERY_RATE_PERCENT", 3f, 7f).scaledBy(1.5f));
        assertEquals(ModifierLine.range("SENSOR_PROFILE_PERCENT", -20f, -11f), ModifierLine.range("SENSOR_PROFILE_PERCENT", -13f, -7f).scaledBy(1.5f));
        assertEquals(ModifierLine.range("HULL_MULT", 0.5f, 0.8f), ModifierLine.range("HULL_MULT", 0.3f, 0.5f).scaledBy(1.5f));
        assertEquals(ModifierLine.perHullSize("ARMOR_FLAT", List.of(15f, 30f, 45f, 75f)),
                ModifierLine.perHullSize("ARMOR_FLAT", List.of(10f, 20f, 30f, 50f)).scaledBy(1.5f));
    }

    @Test
    void theRollOnlyPicksAvailableTiersByTheirWeights() {
        Random random = new Random(2L);
        assertNull(CorruptionTier.roll(EnumSet.noneOf(CorruptionTier.class), random));
        assertEquals(CorruptionTier.THIRD, CorruptionTier.roll(EnumSet.of(CorruptionTier.THIRD), random));

        Map<CorruptionTier, Integer> raisedOnly = rollCounts(EnumSet.of(CorruptionTier.SECOND, CorruptionTier.THIRD), random);
        Map<CorruptionTier, Integer> everyTier = rollCounts(EnumSet.allOf(CorruptionTier.class), random);
        assertNull(raisedOnly.get(CorruptionTier.FIRST));
        assertEquals(secondTierShare(everyTier), secondTierShare(raisedOnly), 0.015);
    }

    private static Map<CorruptionTier, Integer> rollCounts(EnumSet<CorruptionTier> available, Random random) {
        Map<CorruptionTier, Integer> counts = new EnumMap<>(CorruptionTier.class);
        for (int trial = 0; trial < 40_000; trial++) {
            counts.merge(CorruptionTier.roll(available, random), 1, Integer::sum);
        }
        return counts;
    }

    private static double secondTierShare(Map<CorruptionTier, Integer> counts) {
        int second = counts.get(CorruptionTier.SECOND);
        return second / (double) (second + counts.get(CorruptionTier.THIRD));
    }

    private static void assertGrowsAwayFromZero(Modifier lower, Modifier higher) {
        assertEquals(lower.lines().size(), higher.lines().size());
        for (int lineIndex = 0; lineIndex < lower.lines().size(); lineIndex++) {
            ModifierLine lowerLine = lower.lines().get(lineIndex);
            ModifierLine higherLine = higher.lines().get(lineIndex);
            assertEquals(lowerLine.effectName(), higherLine.effectName());
            assertTrue(Math.abs(higherLine.min()) > Math.abs(lowerLine.min()), lowerLine + " -> " + higherLine);
            assertTrue(Math.abs(higherLine.max()) > Math.abs(lowerLine.max()), lowerLine + " -> " + higherLine);
            assertEquals(Math.signum(lowerLine.min()), Math.signum(higherLine.min()), lowerLine + " -> " + higherLine);
        }
    }
}
