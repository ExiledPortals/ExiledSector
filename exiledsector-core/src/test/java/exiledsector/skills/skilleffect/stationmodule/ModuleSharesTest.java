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
    void statsFixedAtBuildAreSharedLikeAnyOtherBecauseTheShareLandsBeforeTheModuleIsBuilt() {
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("HULL_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("ARMOR_FLAT_FOR_LOW_BASE_ARMOR").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("FLUX_CAPACITY_FLAT").moduleShare());
    }

    @Test
    void modulesOnlyShareFluxHullArmorWeaponDamageAndCriticalStrikes() {
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("MISSILE_WEAPON_DAMAGE_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("KINETIC_DAMAGE_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("CRITICAL_STRIKE_MULTIPLIER_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("FIGHTER_ROLE_ARMOR_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT").moduleShare());
        assertEquals(ModuleShare.SKIP, SkillEffect.byName("FIGHTER_ROLE_TOP_SPEED_PERCENT").moduleShare());
        assertEquals(ModuleShare.SKIP, SkillEffect.byName("SHIELD_DAMAGE_TAKEN_MULT").moduleShare());
        assertEquals(ModuleShare.SKIP, SkillEffect.byName("DAMAGE_TAKEN_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("BALLISTIC_WEAPON_RANGE_PERCENT").moduleShare());
        assertEquals(ModuleShare.SHARE, SkillEffect.byName("FIGHTER_WEAPON_RANGE_PERCENT").moduleShare());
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
