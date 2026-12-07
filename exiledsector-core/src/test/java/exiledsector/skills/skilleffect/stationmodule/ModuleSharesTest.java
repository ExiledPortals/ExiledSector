package exiledsector.skills.skilleffect.stationmodule;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleSharesTest {

    @Test
    void anUnlistedListenerEffectTakesItsListedSiblingsShare() {
        assertEquals(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT.moduleShare(), AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT.moduleShare());
    }

    @Test
    void sharedEffectsNeedNoCombatTickBecauseTheShareNeverAdvancesThem() {
        Set<String> advancing = new TreeSet<>();
        for (String name : SkillEffectNames.all()) {
            SkillEffect effect = SkillEffect.byName(name);
            if (effect.moduleShare() == ModuleShare.SHARE && effect.advancesInCombat()) {
                advancing.add(name);
            }
        }

        assertTrue(advancing.isEmpty(), "These SHARE effects need a combat tick the share never runs: " + advancing);
    }
}
