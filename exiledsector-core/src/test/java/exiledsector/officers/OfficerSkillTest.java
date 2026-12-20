package exiledsector.officers;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OfficerSkillTest {

    private static final SkillEffect HULL_ITEMS = SkillEffect.byName("SOCKETED_HULL_ITEM_EFFECT_PERCENT");
    private static final SkillEffect CHANCE = SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT");
    private static final SkillEffect MULTIPLIER = SkillEffect.byName("CRITICAL_STRIKE_MULTIPLIER_FLAT");

    @Test
    void anUnlearnedSkillHasNoEffects() {
        OfficerSkill skill = new OfficerSkill("skill", List.of(new SkillTypeEffect(CHANCE, 5f)), List.of());

        assertEquals(List.of(), skill.effectsAt(0f));
    }

    @Test
    void theBaseLevelHasOnlyTheBaseEffects() {
        OfficerSkill skill = new OfficerSkill("skill", List.of(new SkillTypeEffect(CHANCE, 5f)), List.of(new SkillTypeEffect(MULTIPLIER, 25f)));

        assertEquals(List.of(new SkillTypeEffect(CHANCE, 5f)), skill.effectsAt(1f));
    }

    @Test
    void theEliteLevelAddsItsEffectsToTheBaseOnes() {
        OfficerSkill skill = new OfficerSkill("skill", List.of(new SkillTypeEffect(CHANCE, 5f)), List.of(new SkillTypeEffect(MULTIPLIER, 25f)));

        assertEquals(List.of(new SkillTypeEffect(CHANCE, 5f), new SkillTypeEffect(MULTIPLIER, 25f)), skill.effectsAt(2f));
    }

    @Test
    void anEliteEffectReplacesTheBaseEffectOfTheSameName() {
        OfficerSkill skill = new OfficerSkill("skill", List.of(new SkillTypeEffect(HULL_ITEMS, 20f)), List.of(new SkillTypeEffect(HULL_ITEMS, 33f)));

        assertEquals(List.of(new SkillTypeEffect(HULL_ITEMS, 33f)), skill.effectsAt(2f));
    }
}
