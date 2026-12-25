package exiledsector.effectsource;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillConflictWarningsTest {

    @Test
    void recordingForTwoDifferentVariantsKeepsBothEntries() {
        ShipVariantAPI a = TestVariant.create();
        ShipVariantAPI b = TestVariant.create();

        SkillConflictWarnings.recordRemoval(a, "adaptiveshields", "frontemitter");
        SkillConflictWarnings.recordRemoval(b, "armoredcladding", "hull");

        assertEquals(new SkillConflictWarnings.Removal("adaptiveshields", "frontemitter"), SkillConflictWarnings.get(a));
        assertEquals(new SkillConflictWarnings.Removal("armoredcladding", "hull"), SkillConflictWarnings.get(b));
    }

    @Test
    void clearRemovesOnlyTheGivenVariantsEntry() {
        ShipVariantAPI a = TestVariant.create();
        ShipVariantAPI b = TestVariant.create();
        SkillConflictWarnings.recordRemoval(a, "adaptiveshields", "frontemitter");
        SkillConflictWarnings.recordRemoval(b, "armoredcladding", "hull");

        SkillConflictWarnings.clear(a);

        assertNull(SkillConflictWarnings.get(a));
        assertEquals("armoredcladding", SkillConflictWarnings.get(b).removedHullModId());
    }

    @Test
    void aNewRemovalReplacesTheOldOneAndLeavesOtherTagsAlone() {
        ShipVariantAPI variant = TestVariant.variant().tags("some_other_tag").build();

        SkillConflictWarnings.recordRemoval(variant, "adaptiveshields", "frontemitter");
        SkillConflictWarnings.recordRemoval(variant, "armoredcladding", "hull");

        assertEquals(new SkillConflictWarnings.Removal("armoredcladding", "hull"), SkillConflictWarnings.get(variant));
        assertEquals(2, variant.getTags().size());
        assertTrue(variant.getTags().contains("some_other_tag"));
    }

    @Test
    void getReturnsNullForAVariantThatWasNeverRecorded() {
        assertNull(SkillConflictWarnings.get(TestVariant.create()));
    }
}
