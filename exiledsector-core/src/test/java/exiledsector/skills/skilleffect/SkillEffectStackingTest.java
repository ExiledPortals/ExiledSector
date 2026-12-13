package exiledsector.skills.skilleffect;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillEffectStackingTest {

    @Test
    void stackingFollowsTheStatModeRatherThanTheName() {
        assertTrue(PhaseSkillEffect.COMBAT_BOOST_WHILE_PHASED.isMultiplicative());
        assertTrue(FighterSkillEffect.CONVERTED_HANGAR_REFIT_TIME_MULT.isMultiplicative());
        assertEquals(StatMode.PERCENT, FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT.statMode());
    }

    @Test
    void signedListenerMultipliersCompoundPerNodeAndStopAtMinusOneHundred() {
        SkillEffect sacrifice = SpecialSkillEffect.SACRIFICE_DAMAGE_TAKEN_MULT;
        assertTrue(sacrifice.isMultiplicative());
        assertEquals(-84f, permanentTotal(sacrifice, -60f, -60f), 0.01f);
        assertEquals(-100f, permanentTotal(sacrifice, -150f), 0.01f);
        assertEquals(96f, permanentTotal(WeaponSkillEffect.PLASMA_AGGREGATOR_FIRE_RATE_MULT, 40f, 40f), 0.01f);
    }

    @Test
    void reductionListenersCombineWhatEachNodeLeavesAndStopAtOneHundred() {
        SkillEffect mineScar = ScarSkillEffect.SCAR_MINE_DAMAGE_TAKEN_MULT;
        assertTrue(mineScar.combinesAsReduction());
        assertFalse(mineScar.isMultiplicative());
        assertEquals(51f, permanentTotal(mineScar, 30f, 30f), 0.01f);
        assertEquals(84f, permanentTotal(mineScar, 60f, 60f), 0.01f);
        assertEquals(96f, permanentTotal(mineScar, 80f, 80f), 0.01f);
        assertEquals(100f, permanentTotal(mineScar, 150f), 0.01f);
        assertEquals(100f, permanentTotal(mineScar, 150f, 30f), 0.01f);
        assertTrue(FighterSkillEffect.FIGHTER_WING_DAMAGE_TAKEN_MULT_PER_FIGHTER.combinesAsReduction());
        assertTrue(ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_FROM_AUTOMATED_MULT.combinesAsReduction());
    }

    @ParameterizedTest
    @CsvSource({
            "ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_MULT, -10, -19",
            "TERMINAL_DESCENT_HULL_DAMAGE_TAKEN_MULT, -10, -19",
            "ALLY_ARMOR_DAMAGE_TAKEN_MULT_PER_DMOD, 10, 19",
            "HULL_DAMAGE_TAKEN_MULT_PER_CREW_LOST, 10, 19",
            "AURA_ARMOR_DAMAGE_TAKEN_MULT, 10, 19",
            "AURA_HULL_DAMAGE_TAKEN_MULT, 10, 19"
    })
    void twoCopiesOfAListenerBackedLessEffectCompoundRatherThanAdd(String effectName, float magnitude, float compounded) {
        SkillEffect effect = SkillEffect.byName(effectName);

        assertTrue(effect.isPooled());
        assertEquals(compounded, permanentTotal(effect, magnitude, magnitude), 0.001f);
    }

    private static float permanentTotal(SkillEffect effect, float... magnitudes) {
        List<EffectContribution> contributions = new ArrayList<>();
        for (float magnitude : magnitudes) {
            contributions.add(EffectContribution.scaledPermanent("node", "node_", List.of(new SkillTypeEffect(effect, magnitude))));
        }
        return EffectTotals.of(contributions, 1f).groups().get(0).totals().get(effect);
    }
}
