package exiledsector.items.modifier;

import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.tags.TagWeights;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TagInhibitorWeightsTest {

    private static PoolEntry tagged(String effectName, float weight, String... tags) {
        return new PoolEntry(new Modifier(effectName, ModifierSlot.PREFIX, List.of(ModifierLine.range(effectName, 4f, 6f)), Set.of(tags), false), weight);
    }

    private static int beamRolls(TagWeights tagWeights) {
        List<List<PoolEntry>> sides = List.of(List.of(tagged("BEAM_WEAPON_DAMAGE_PERCENT", 1f, "beam"), tagged("HULL_MULT", 4f, "hull"),
                tagged("ARMOR_PERCENT", 4f, "armour")));
        int beamRolls = 0;
        for (long seed = 0; seed < 400; seed++) {
            if ("BEAM_WEAPON_DAMAGE_PERCENT".equals(AffixLayout.rollFrom(sides, new Random(seed), tagWeights).modifierId())) {
                beamRolls++;
            }
        }
        return beamRolls;
    }

    @Test
    void aTagInhibitorMakesItsTagFarLessLikelyToRoll() {
        int unweighted = beamRolls(TagWeights.NONE);
        int inhibited = beamRolls(CraftingInhibitor.tagWeights(List.of(CraftingInhibitor.BEAM)));

        assertTrue(inhibited * 2 < unweighted, unweighted + " -> " + inhibited);
    }

    @Test
    void severalTagInhibitorsInhibitEachTagWithoutStackingOnAModifierCarryingBoth() {
        TagWeights tagWeights = CraftingInhibitor.tagWeights(List.of(CraftingInhibitor.BEAM, CraftingInhibitor.ARMOUR, CraftingInhibitor.PREFIX));

        assertEquals(CraftingInhibitor.INHIBITED_TAG_MULTIPLIER, tagged("BEAM_WEAPON_DAMAGE_PERCENT", 1f, "beam").biasedWeight(tagWeights), 0.0001f);
        assertEquals(CraftingInhibitor.INHIBITED_TAG_MULTIPLIER, tagged("ARMOR_PERCENT", 1f, "armour", "beam").biasedWeight(tagWeights), 0.0001f);
        assertEquals(1f, tagged("HULL_MULT", 1f, "hull").biasedWeight(tagWeights), 0.0001f);
    }

    @Test
    void slotInhibitorsInhibitNoTagAndTagInhibitorsGuardNoSide() {
        assertSame(TagWeights.NONE, CraftingInhibitor.tagWeights(List.of(CraftingInhibitor.PREFIX, CraftingInhibitor.SUFFIX)));
        assertEquals(Set.of(ModifierSlot.PREFIX), CraftingInhibitor.inhibitedSlots(List.of(CraftingInhibitor.PREFIX, CraftingInhibitor.PHASE)));
        assertEquals(Set.of(CraftingInhibitor.PHASE), CraftingInhibitor.tagInhibitors(List.of(CraftingInhibitor.PREFIX, CraftingInhibitor.PHASE)));
        Set<CraftingInhibitor> allTagInhibitors = CraftingInhibitor.tagInhibitors(EnumSet.allOf(CraftingInhibitor.class));
        assertEquals(7, allTagInhibitors.size());
        for (CraftingInhibitor inhibitor : allTagInhibitors) {
            assertTrue(CraftingInhibitor.inhibitedSlots(List.of(inhibitor)).isEmpty(), inhibitor.name());
            assertFalse(inhibitor.growable(), inhibitor.name());
        }
    }
}
