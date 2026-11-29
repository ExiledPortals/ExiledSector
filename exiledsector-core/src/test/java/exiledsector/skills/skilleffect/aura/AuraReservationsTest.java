package exiledsector.skills.skilleffect.aura;

import exiledsector.ProjectFiles;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuraReservationsTest {

    @AfterEach
    void tearDown() {
        AuraReservations.clear();
    }

    @Test
    void everyAuraHasARowAndEveryRowNamesAnAura() throws Exception {
        JSONArray rows = ProjectFiles.csvRows(AuraReservations.dataPath());
        Set<Aura> listed = EnumSet.noneOf(Aura.class);
        for (int index = 0; index < rows.length(); index++) {
            String auraId = rows.getJSONObject(index).optString(AuraReservations.AURA_COLUMN);
            Aura aura = Aura.byId(auraId);
            assertNotNull(aura, () -> "no aura has the id " + auraId);
            listed.add(aura);
        }

        assertEquals(EnumSet.allOf(Aura.class), listed);
        assertEquals(List.of(), AuraReservations.register(rows));
    }

    @Test
    void theShippedPercentsLoadForEveryAura() throws Exception {
        AuraReservations.register(ProjectFiles.csvRows(AuraReservations.dataPath()));

        for (Aura aura : Aura.values()) {
            assertTrue(AuraReservations.percentOf(aura) > 0f, aura::id);
        }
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

    @Test
    void anAuraWithoutLoadedDataReservesNothing() {
        assertEquals(0f, AuraReservations.percentOf(Aura.GRAVITY_DRAG));
    }
}
