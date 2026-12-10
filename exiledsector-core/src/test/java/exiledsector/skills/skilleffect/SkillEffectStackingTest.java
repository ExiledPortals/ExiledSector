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

    private static float permanentTotal(SkillEffect effect, float... magnitudes) {
        List<EffectContribution> contributions = new ArrayList<>();
        for (float magnitude : magnitudes) {
            contributions.add(EffectContribution.scaledPermanent("node", "node_", List.of(new SkillTypeEffect(effect, magnitude))));
        }
        return EffectTotals.of(contributions, 1f).groups().get(0).totals().get(effect);
    }
}
