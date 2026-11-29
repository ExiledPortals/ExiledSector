package exiledsector.skills.skilleffect.aura;

import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuraDescriptionTest {

    @BeforeEach
    void setUp() throws Exception {
        AuraReservations.register(new JSONArray()
                .put(new JSONObject().put("aura", "rate_of_fire").put("percent", "15"))
                .put(new JSONObject().put("aura", "gravity_drag").put("percent", "20")));
    }

    @AfterEach
    void tearDown() {
        AuraReservations.clear();
    }

    private static String describe(SkillEffect effect, SkillTypeEffect... effects) {
        DescribeContext context = DescribeContext.of(List.of(effects), null);
        return effect.description(context.magnitudeOf(effect), context).plain();
    }

    @Test
    void anAurasMainLineShowsItsReservationDividedByEfficiency() {
        String plain = describe(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, new SkillTypeEffect(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f));
        String efficient = describe(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, new SkillTypeEffect(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f),
                new SkillTypeEffect(AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, 50f));

        assertTrue(plain.contains("15% of flux capacity"), plain);
        assertTrue(efficient.contains("10% of flux capacity"), efficient);
    }

    @Test
    void theRangeShownIncludesAuraRange() {
        String line = describe(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, new SkillTypeEffect(AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f),
                new SkillTypeEffect(AuraSkillEffect.AURA_RANGE_PERCENT, 25f));

        assertTrue(line.contains("within " + Math.round(RateOfFireAuraField.RANGE * 1.25f) + " su"), line);
    }

    @Test
    void auxiliaryScreenAddsItsFlatRangeBeforeAuraRange() {
        String line = describe(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT, new SkillTypeEffect(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT, 10f),
                new SkillTypeEffect(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT, 400f), new SkillTypeEffect(AuraSkillEffect.AURA_RANGE_PERCENT, 50f));

        assertTrue(line.contains("within " + Math.round((AuxiliaryScreenField.RANGE + 400f) * 1.5f) + " su"), line);
    }

    @Test
    void anAuraWithTwoMainLinesShowsItsReservationOnce() {
        SkillTypeEffect drag = new SkillTypeEffect(AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT, 5f);
        SkillTypeEffect phasedDrag = new SkillTypeEffect(AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT, 5f);

        assertTrue(describe(AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT, drag, phasedDrag).contains("flux capacity"));
        assertFalse(describe(AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT, drag, phasedDrag).contains("flux capacity"));
        assertTrue(describe(AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT, phasedDrag).contains("flux capacity"));
    }

    @Test
    void anAuraWithoutReservationDataShowsNoReservationLine() {
        String line = describe(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, new SkillTypeEffect(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f));

        assertFalse(line.contains("flux capacity"), line);
    }
}
