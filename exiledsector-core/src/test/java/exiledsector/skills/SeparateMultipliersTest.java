package exiledsector.skills;

import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SeparateMultipliersTest {

    private static final DefenseSkillEffect ARMOR_MULT = DefenseSkillEffect.ARMOR_MULT;

    private static EffectContribution pooled(String id, float magnitude) {
        return new EffectContribution(id, id + "_", List.of(new SkillTypeEffect(ARMOR_MULT, magnitude)), null, null, false, false);
    }

    private static EffectContribution separate(String id, float magnitude) {
        return new EffectContribution(id, id + "_", List.of(new SkillTypeEffect(ARMOR_MULT, magnitude)), null, null, false, false, true);
    }

    private static float permanentTotal(EffectTotals totals) {
        return totals.groups().get(0).totals().get(ARMOR_MULT);
    }

    @Test
    void pooledMultipliersAddUpBeforeTheyMultiply() {
        EffectTotals totals = EffectTotals.of(List.of(pooled("a", 10f), pooled("b", 10f)), 1f);

        assertEquals(20f, totals.pooledMultipliers().get(ARMOR_MULT), 1e-4f);
        assertEquals(20f, permanentTotal(totals), 1e-4f);
    }

    @Test
    void separateMultipliersCompoundWithThePoolAndEachOther() {
        EffectTotals mixed = EffectTotals.of(List.of(pooled("a", 10f), separate("b", 10f)), 1f);
        assertEquals(10f, mixed.pooledMultipliers().get(ARMOR_MULT), 1e-4f);
        assertEquals(21f, permanentTotal(mixed), 1e-4f);

        EffectTotals separateOnly = EffectTotals.of(List.of(separate("a", 10f), separate("b", 10f)), 1f);
        assertFalse(separateOnly.pooledMultipliers().containsKey(ARMOR_MULT));
        assertEquals(21f, permanentTotal(separateOnly), 1e-4f);
    }

    @Test
    void temporaryContributionsIgnoreTheFlag() {
        EffectContribution temporary = new EffectContribution("t", "t_", List.of(new SkillTypeEffect(ARMOR_MULT, 10f)), 30f, null, false, false, true);
        EffectTotals totals = EffectTotals.of(List.of(temporary, separate("s", 10f)), 1f);

        assertEquals(2, totals.groups().size());
        assertEquals(10f, permanentTotal(totals), 1e-4f);
    }
}
