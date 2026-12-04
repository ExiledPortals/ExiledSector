package exiledsector.skills.skilleffect.stationmodule;

import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleSharesTest {

    private static Set<String> effectsUsedInSkillTypes() throws IOException {
        String json = Files.readString(Path.of("data/skilltrees/skill_types.json"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("\"effect\"\\s*:\\s*\"([A-Z0-9_]+)\"").matcher(json);
        Set<String> names = new TreeSet<>();
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    @Test
    void everyEffectUsedInSkillTypesHasAModuleShareValue() throws IOException {
        Set<String> unclassified = new TreeSet<>();
        for (String name : effectsUsedInSkillTypes()) {
            if (!ModuleShares.isClassified(SkillEffect.byName(name))) {
                unclassified.add(name);
            }
        }

        assertTrue(unclassified.isEmpty(), "Classify these effects for modules in ModuleShares: " + unclassified);
    }

    @Test
    void theListedSiblingsOfAnUnlistedListenerEffectNeverDisagree() {
        Map<Class<?>, Set<ModuleShare>> listedShares = ModuleShares.listedSharesByListenerType();
        Set<String> ambiguous = new TreeSet<>();
        for (String name : SkillEffectNames.all()) {
            Class<?> listenerType = ModuleShares.listenerTypeOf(SkillEffect.byName(name));
            Set<ModuleShare> siblingShares = listenerType == null ? Set.of() : listedShares.getOrDefault(listenerType, Set.of());
            if (!ModuleShares.classifiedNames().contains(name) && siblingShares.size() > 1) {
                ambiguous.add(name + " " + siblingShares);
            }
        }

        assertTrue(ambiguous.isEmpty(), "The listed effects sharing these effects' listeners disagree, so list them in ModuleShares: " + ambiguous);
    }

    @Test
    void anUnlistedListenerEffectTakesItsListedSiblingsShare() {
        assertFalse(ModuleShares.classifiedNames().contains(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT.name()));
        assertEquals(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT.moduleShare(), AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT.moduleShare());
    }

    @Test
    void everyClassifiedNameIsARegisteredEffect() {
        Set<String> unknown = new TreeSet<>(ModuleShares.classifiedNames());
        unknown.removeAll(SkillEffectNames.all());

        assertTrue(unknown.isEmpty(), "ModuleShares lists effects that don't exist: " + unknown);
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
    void onlyEffectsListedByNameAreShared() {
        Set<String> inherited = new TreeSet<>();
        for (String name : SkillEffectNames.all()) {
            if (SkillEffect.byName(name).moduleShare() == ModuleShare.SHARE && !ModuleShares.classifiedNames().contains(name)) {
                inherited.add(name);
            }
        }

        assertTrue(inherited.isEmpty(), "These effects are shared only through their listener, so list them in ModuleShares: " + inherited);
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

    @Test
    void effectsLeftOutOfTheTableAreExcluded() {
        for (String name : SkillEffectNames.all()) {
            if (!ModuleShares.isClassified(SkillEffect.byName(name))) {
                assertEquals(ModuleShare.EXCLUDE, SkillEffect.byName(name).moduleShare(), name);
            }
        }
    }
}
