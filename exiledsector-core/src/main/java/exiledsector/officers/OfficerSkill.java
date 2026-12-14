package exiledsector.officers;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.List;

public record OfficerSkill(String id, List<SkillTypeEffect> baseEffects, List<SkillTypeEffect> eliteEffects) {

    public static final float ELITE_LEVEL = 2f;

    public List<SkillTypeEffect> effectsAt(float level) {
        if (level <= 0f) {
            return List.of();
        }
        if (level < ELITE_LEVEL) {
            return baseEffects;
        }
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (SkillTypeEffect baseEffect : baseEffects) {
            if (!eliteReplaces(baseEffect.effect())) {
                effects.add(baseEffect);
            }
        }
        effects.addAll(eliteEffects);
        return List.copyOf(effects);
    }

    private boolean eliteReplaces(SkillEffect effect) {
        for (SkillTypeEffect eliteEffect : eliteEffects) {
            if (eliteEffect.effect() == effect) {
                return true;
            }
        }
        return false;
    }
}
