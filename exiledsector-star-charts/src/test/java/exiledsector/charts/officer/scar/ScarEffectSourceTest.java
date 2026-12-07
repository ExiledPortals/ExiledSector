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
    void effectsScaleWithStacks() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_PD_DAMAGE_TO_MISSILES_PERCENT, 15f),
                new ScarRow.Effect(HullFeature.ANY, ScarSkillEffect.SCAR_MISSILE_DAMAGE_TAKEN_PERCENT, -10f));
        List<SkillTypeEffect> effects = ScarEffectSource.effects(row, 3, ScarFixtures.SHIELDED_WARSHIP);
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_PD_DAMAGE_TO_MISSILES_PERCENT, 45f),
                new SkillTypeEffect(ScarSkillEffect.SCAR_MISSILE_DAMAGE_TAKEN_PERCENT, -30f)), effects);
    }

    @Test
    void onlyEffectsFittingTheHullApply() {
        ScarRow row = ScarFixtures.row("test_scar", null, 0f,
                new ScarRow.Effect(HullFeature.SHIELDS, ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_PERCENT, -8f),
                new ScarRow.Effect(HullFeature.NO_SHIELDS, ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_PERCENT, -10f));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_SHIELD_DAMAGE_TAKEN_PERCENT, -8f)),
                ScarEffectSource.effects(row, 1, ScarFixtures.SHIELDED_WARSHIP));
        assertEquals(List.of(new SkillTypeEffect(ScarSkillEffect.SCAR_KINETIC_DAMAGE_TAKEN_PERCENT, -10f)),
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
