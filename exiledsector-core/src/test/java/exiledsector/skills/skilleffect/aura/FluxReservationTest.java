package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import exiledsector.skills.skilleffect.SkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FluxReservationTest {

    private static final float EPSILON = 1e-4f;

    @BeforeEach
    void setUp() throws Exception {
        AuraReservations.register(new JSONArray()
                .put(row("malfunction", 15f))
                .put(row("rate_of_fire", 20f))
                .put(row("gravity_drag", 30f))
                .put(row("terrifying_presence", 10f))
                .put(row("auxiliary_screen", 40f))
                .put(row("dmod", 50f)));
    }

    @AfterEach
    void tearDown() {
        AuraReservations.clear();
    }

    private static JSONObject row(String auraId, float percent) throws Exception {
        return new JSONObject().put("aura", auraId).put("percent", String.valueOf(percent));
    }

    @Test
    void oneAuraReservesItsListedShare() {
        assertEquals(15f, FluxReservation.reservedPercent(Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f)), EPSILON);
    }

    @Test
    void severalAurasAddTheirShares() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f);

        assertEquals(35f, FluxReservation.reservedPercent(totals), EPSILON);
    }

    @Test
    void anAuraWithSeveralMainEffectsReservesOnce() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT, 10f, AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT, 5f);

        assertEquals(30f, FluxReservation.reservedPercent(totals), EPSILON);
        assertEquals(30f, FluxReservation.reservedPercent(Map.of(AuraSkillEffect.GRAVITY_DRAG_PHASED_TIMEFLOW_MULT, 5f)), EPSILON);
    }

    @Test
    void efficiencyDividesEveryShare() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f,
                AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, 100f);

        assertEquals(17.5f, FluxReservation.reservedPercent(totals), EPSILON);
    }

    @Test
    void negativeEfficiencyMultipliesTheShare() {
        Map<SkillEffect, Float> halfReduced = Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f,
                AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, -50f);
        Map<SkillEffect, Float> fullyReduced = Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f,
                AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, -100f);

        assertEquals(22.5f, FluxReservation.reservedPercent(halfReduced), EPSILON);
        assertEquals(30f, FluxReservation.reservedPercent(fullyReduced), EPSILON);
    }

    @Test
    void theTotalIsClampedToTheMaximum() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_MULT, 10f,
                AuraSkillEffect.ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD, 2f);

        assertEquals(FluxReservation.MAX_RESERVED_PERCENT, FluxReservation.reservedPercent(totals), EPSILON);
    }

    @Test
    void bothDModAuraEffectsReserveOnce() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.ALLY_ARMOR_DAMAGE_TAKEN_PERCENT_PER_DMOD, 1.5f,
                AuraSkillEffect.ALLY_TOP_SPEED_PERCENT_PER_DMOD, 2.5f);

        assertEquals(50f, FluxReservation.reservedPercent(totals), EPSILON);
    }

    @Test
    void anAuraMatchingAHullModReservesNothing() {
        assertEquals(0f, FluxReservation.reservedPercent(Map.of(AuraSkillEffect.ENTROPY_PROJECTOR_ARCS_FLAT, 2f)), EPSILON);
    }

    @Test
    void noAuraReservesNothing() {
        assertEquals(0f, FluxReservation.reservedPercent(Map.of()), EPSILON);
        assertEquals(0f, FluxReservation.reservedPercent(Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 0f)), EPSILON);
    }

    @Test
    void refiningEffectsAloneReserveNothing() {
        Map<SkillEffect, Float> totals = Map.of(AuraSkillEffect.TERRIFYING_PRESENCE_RANGE_PERCENT, 50f,
                AuraSkillEffect.SMALLER_ALLY_DAMAGE_TAKEN_RANGE_FLAT, 400f, AuraSkillEffect.ENTROPY_PROJECTOR_CHAIN_CHANCE_PERCENT, 20f,
                AuraSkillEffect.AURA_EFFECT_PERCENT, 20f, AuraSkillEffect.AURA_AREA_OF_EFFECT_PERCENT, 20f,
                AuraSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT, 20f);

        assertEquals(0f, FluxReservation.reservedPercent(totals), EPSILON);
    }

    @Test
    void applyingMultipliesFluxCapacityAfterItsOtherBonuses() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat fluxCapacity = new MutableStat(1000f);
        when(stats.getFluxCapacity()).thenReturn(fluxCapacity);
        fluxCapacity.modifyPercent("capacitors", 50f);

        FluxReservation.apply(stats, Map.of(AuraSkillEffect.MALFUNCTION_AURA_PERCENT, 5f, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT, 10f));

        assertEquals(1500f * 0.65f, fluxCapacity.getModifiedValue(), 0.01f);
    }

    @Test
    void aShipWithoutAurasLeavesFluxCapacityUntouched() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);

        FluxReservation.apply(stats, Map.of(AuraSkillEffect.AURA_AREA_OF_EFFECT_PERCENT, 20f));

        verify(stats, never()).getFluxCapacity();
    }
}
