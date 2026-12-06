package exiledsector.skills.skilleffect.scar;

import exiledsector.skills.skilleffect.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ScarSkillEffectTest {

    @Test
    void everyScarEffectIsRegisteredUnderItsOwnName() {
        for (ScarSkillEffect effect : ScarSkillEffect.values()) {
            assertSame(effect, SkillEffect.byName(effect.name()));
        }
    }

    @Test
    void everyScarEffectIsNamedScarAndEndsInPercentOrMult() {
        List<String> misnamed = new ArrayList<>();
        for (ScarSkillEffect effect : ScarSkillEffect.values()) {
            String name = effect.name();
            if (!name.startsWith("SCAR_") || !(name.endsWith("_PERCENT") || name.endsWith("_MULT"))) {
                misnamed.add(name);
            }
        }
        assertEquals(List.of(), misnamed);
    }
}
