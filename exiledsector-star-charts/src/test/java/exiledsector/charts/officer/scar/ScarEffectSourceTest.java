package exiledsector.charts.officer.scar;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScarEffectSourceTest {

    @BeforeEach
    void loadScars() throws Exception {
        ScarFixtures.loadShipped();
    }

    @Test
    void percentEffectsAddUpAcrossStacksWhileMultipliersCompound() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_PD_DAMAGE_TO_MISSILES_PERCENT, 15f),
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_MISSILE_DAMAGE_TAKEN_MULT, -10f));
        List<SkillTypeEffect> effects = ScarEffectSource.effects(row, 3, ScarFixtures.SHIELDED_WARSHIP);
        assertEquals(2, effects.size());
        assertEquals(new SkillTypeEffect(ScarSkillEffect.SCAR_PD_DAMAGE_TO_MISSILES_PERCENT, 45f), effects.get(0));
        assertEquals(ScarSkillEffect.SCAR_MISSILE_DAMAGE_TAKEN_MULT, effects.get(1).effect());
        assertEquals((0.9f * 0.9f * 0.9f - 1f) * 100f, effects.get(1).magnitude(), 1e-3f);
    }

    @Test
    void tenCopiesOfALessDamageTakenScarCompoundAndNeverReachFullImmunity() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_ENERGY_DAMAGE_TAKEN_MULT, -12f));
        float magnitude = ScarEffectSource.effects(row, 10, ScarFixtures.SHIELDED_WARSHIP).get(0).magnitude();
        assertEquals(-(1f - (float) Math.pow(0.88, 10)) * 100f, magnitude, 1e-3f);
        assertTrue(ScarEffectSource.effects(row, 100, ScarFixtures.SHIELDED_WARSHIP).get(0).magnitude() > -100f);
    }

    @Test
    void reductionListenerScarsCompoundTheirPositiveReduction() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_MINE_DAMAGE_TAKEN_MULT, 20f),
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_COLLISION_DAMAGE_TAKEN_MULT, 25f),
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_FROM_AUTOMATED_MULT, 10f));
        List<SkillTypeEffect> effects = ScarEffectSource.effects(row, 5, ScarFixtures.SHIELDED_WARSHIP);
        assertEquals((1f - (float) Math.pow(0.8, 5)) * 100f, effects.get(0).magnitude(), 1e-3f);
        assertEquals((1f - (float) Math.pow(0.75, 5)) * 100f, effects.get(1).magnitude(), 1e-3f);
        assertEquals((1f - (float) Math.pow(0.9, 5)) * 100f, effects.get(2).magnitude(), 1e-3f);
    }

    @Test
    void conditionalLessDamageTakenScarsCompound() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_DAMAGE_TAKEN_NEAR_ALLIES_MULT, -8f),
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_DAMAGE_TAKEN_AT_LOW_HULL_MULT, -10f));
        List<SkillTypeEffect> effects = ScarEffectSource.effects(row, 2, ScarFixtures.SHIELDED_WARSHIP);
        assertEquals((0.92f * 0.92f - 1f) * 100f, effects.get(0).magnitude(), 1e-3f);
        assertEquals((0.9f * 0.9f - 1f) * 100f, effects.get(1).magnitude(), 1e-3f);
    }

    @Test
    void oneCopyAppliesTheRowsMagnitudeUnchanged() {
        for (ScarRow row : ScarTable.rows()) {
            for (ScarRow.Effect effect : row.effects()) {
                assertEquals(effect.magnitudePerStack(), effect.magnitude(1), 1e-4f, row.id() + " " + effect.effect());
            }
        }
    }

    @Test
    void onlyEffectsFittingTheHullApply() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.SHIELDS, ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_MULT, -8f),
                new ScarRow.Effect(HullFeature.NO_SHIELDS, ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_MULT, -10f));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_MULT, -8f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.SHIELDED_WARSHIP));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_MULT, -10f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.UNSHIELDED_WARSHIP));
    }

    @Test
    void shieldShapeDecidesWhichEffectApplies() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.FRONT_SHIELD, ScarSkillEffect.SCAR_SHIELD_ARC_PERCENT, 15f),
                new ScarRow.Effect(HullFeature.OMNI_SHIELD, ScarSkillEffect.SCAR_SHIELD_TURN_RATE_PERCENT, 20f),
                new ScarRow.Effect(HullFeature.NO_SHIELDS, ScarSkillEffect.SCAR_MANEUVERABILITY_PERCENT, 15f));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_SHIELD_ARC_PERCENT, 15f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.SHIELDED_WARSHIP));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_SHIELD_TURN_RATE_PERCENT, 20f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.OMNI_CARRIER));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_MANEUVERABILITY_PERCENT, 15f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.PHASE_SHIP));
    }

    @Test
    void wingEffectsNeedFighterBays() {
        ScarRow waspStung = ScarTable.row("wasp_stung");
        assertEquals(1, ScarEffectSource.effects(waspStung, 1, ScarFixtures.SHIELDED_WARSHIP).size());
        assertEquals(2, ScarEffectSource.effects(waspStung, 1, ScarFixtures.OMNI_CARRIER).size());
    }

    @Test
    void noStacksUnknownScarsOrHullGiveNoEffects() {
        assertTrue(ScarEffectSource.effects(ScarTable.row("flak_scarred"), 0, ScarFixtures.SHIELDED_WARSHIP).isEmpty());
        assertTrue(ScarEffectSource.effects(null, 2, ScarFixtures.SHIELDED_WARSHIP).isEmpty());
        assertTrue(ScarEffectSource.effects(ScarTable.row("flak_scarred"), 2, null).isEmpty());
    }

    @Test
    void eachScarIsItsOwnContributionAndEffectlessScarsAddNone() throws Exception {
        ScarFixtures.load(new JSONArray()
                .put(new JSONObject().put("id", "doubled").put("effects", "any:SCAR_ARMOR_PERCENT:8"))
                .put(new JSONObject().put("id", "effectless"))
                .put(new JSONObject().put("id", "single").put("effects", "any:SCAR_HULL_PERCENT:5"))
                .put(new JSONObject().put("id", ScarTable.FALLBACK_SCAR_ID)));
        Map<String, Integer> scars = new LinkedHashMap<>();
        scars.put("doubled", 2);
        scars.put("effectless", 1);
        scars.put("single", 1);
        scars.put("no_such_scar", 1);
        List<EffectContribution> contributions = ScarEffectSource.contributions(scars, ScarFixtures.SHIELDED_WARSHIP);
        assertEquals(2, contributions.size());
        assertEquals(new ScarOrigin("doubled"), contributions.get(0).origin());
        assertEquals(ScarEffectSource.MOD_ID_PREFIX + "doubled_", contributions.get(0).modIdPrefix());
        assertEquals(16f, contributions.get(0).effects().get(0).magnitude());
        assertEquals(new ScarOrigin("single"), contributions.get(1).origin());
    }
}
