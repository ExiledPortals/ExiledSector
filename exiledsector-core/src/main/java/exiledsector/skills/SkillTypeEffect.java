package exiledsector.skills;

import exiledsector.skills.skilleffect.SkillEffect;

public record SkillTypeEffect(SkillEffect effect, float magnitude) {

    public boolean isDrawback() {
        return effect.lowerIsBetter() ? magnitude > 0f : magnitude < 0f;
    }
}
