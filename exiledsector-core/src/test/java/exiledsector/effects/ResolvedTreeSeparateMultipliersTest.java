package exiledsector.effects;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResolvedTreeSeparateMultipliersTest {

    @Test
    void separateMultipliersKeepTheirOwnModIdsWhilePooledOnesShareOne() {
        List<SkillTypeEffect> armor = List.of(new SkillTypeEffect(DefenseSkillEffect.ARMOR_MULT, 10f));
        EffectTotals totals = EffectTotals.of(List.of(
                new EffectContribution("pooled", "pooled_", armor, null, null, false, false),
                new EffectContribution("separate", "separate_", armor, null, null, false, false, true)), 1f);

        Map<String, ResolvedTree.AppliedModifier> modifiers = ResolvedTree.appliedModifiersOf(totals);

        assertEquals(List.of("separate_ARMOR_MULT", ResolvedTree.MULTIPLIER_MOD_ID_PREFIX + "ARMOR_MULT"), List.copyOf(modifiers.keySet()));
    }
}
