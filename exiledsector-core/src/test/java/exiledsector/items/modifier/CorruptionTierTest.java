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
        assertEquals(List.of(ModifierLine.range("CR_RECOVERY_RATE_PERCENT", 5f, 11f), ModifierLine.range("SENSOR_PROFILE_PERCENT", -20f, -11f)), second.lines());
        assertEquals(List.of(ModifierLine.range("CR_RECOVERY_RATE_PERCENT", 6f, 14f), ModifierLine.range("SENSOR_PROFILE_PERCENT", -26f, -14f)), third.lines());
        assertEquals(ModifierSlot.IMPLICIT, second.slot());
        assertEquals("tier_2", CorruptionTier.SECOND.overrideColumn());
    }

    @Test
    void aRowStartingAtTierTwoScalesItsTierThreeFromTheTierTwoValues() {
        Modifier base = new Modifier("AURA_IMPLICIT", ModifierSlot.IMPLICIT, List.of(ModifierLine.range("AURA_AREA_OF_EFFECT_PERCENT", 6f, 12f)));

        assertSame(base, CorruptionTier.SECOND.scaledFrom(CorruptionTier.SECOND, base));
        assertEquals(List.of(ModifierLine.range("AURA_AREA_OF_EFFECT_PERCENT", 8f, 16f)), CorruptionTier.THIRD.scaledFrom(CorruptionTier.SECOND, base).lines());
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
    void scalingKeepsTheLinesPrecisionAndScalesHullSizeValues() {
        assertEquals(ModifierLine.range("HULL_MULT", 0.5f, 0.8f), ModifierLine.range("HULL_MULT", 0.3f, 0.5f).scaledBy(1.5f));
        assertEquals(ModifierLine.perHullSize("ARMOR_FLAT", List.of(15f, 30f, 45f, 75f)),
                ModifierLine.perHullSize("ARMOR_FLAT", List.of(10f, 20f, 30f, 50f)).scaledBy(1.5f));
    }

    @Test
    void theRollOnlyPicksAvailableTiersByTheirWeights() {
        Random random = new Random(2L);
        assertNull(CorruptionTier.roll(EnumSet.noneOf(CorruptionTier.class), random));
        assertEquals(CorruptionTier.THIRD, CorruptionTier.roll(EnumSet.of(CorruptionTier.THIRD), random));

        Map<CorruptionTier, Integer> counts = new EnumMap<>(CorruptionTier.class);
        int trials = 40_000;
        for (int trial = 0; trial < trials; trial++) {
            counts.merge(CorruptionTier.roll(EnumSet.of(CorruptionTier.SECOND, CorruptionTier.THIRD), random), 1, Integer::sum);
        }
        assertNull(counts.get(CorruptionTier.FIRST));
        assertEquals(25.0 / 30.0, counts.get(CorruptionTier.SECOND) / (double) trials, 0.01);
    }
}
