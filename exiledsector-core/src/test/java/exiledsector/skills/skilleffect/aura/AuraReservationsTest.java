package exiledsector.skills.skilleffect.aura;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuraReservationsTest {

    @Test
    void aRowForAnAuraMatchingAHullModIsReportedAndSkipped() throws Exception {
        List<String> problems = AuraReservations.register(new JSONArray()
                .put(new JSONObject().put("aura", "entropy_projector").put("percent", "10")));

        assertEquals(1, problems.size());
        assertEquals(0f, AuraReservations.percentOf(Aura.ENTROPY_PROJECTOR));
    }

    @Test
    void anUnknownAuraOrNegativePercentIsReportedAndSkipped() throws Exception {
        JSONArray rows = new JSONArray()
                .put(new JSONObject().put("aura", "malfunction").put("percent", "12"))
                .put(new JSONObject().put("aura", "no_such_aura").put("percent", "10"))
                .put(new JSONObject().put("aura", "rate_of_fire").put("percent", "-5"));

        List<String> problems = AuraReservations.register(rows);

        assertEquals(2, problems.size());
        assertEquals(12f, AuraReservations.percentOf(Aura.MALFUNCTION));
        assertEquals(0f, AuraReservations.percentOf(Aura.RATE_OF_FIRE));
    }
}
