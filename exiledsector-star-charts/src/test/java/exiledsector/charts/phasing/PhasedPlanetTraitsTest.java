package exiledsector.charts.phasing;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PhasedPlanetTraitsTest {

    private static final PhasedPlanetTrait MANTLE = new PhasedPlanetTrait("mantle", "c_mantle", 1f, Map.of(), Map.of("neutron_star", 10f),
            Set.of(), Set.of(), Set.of("furnace"));
    private static final PhasedPlanetTrait FURNACE = new PhasedPlanetTrait("furnace", "c_furnace", 1f, Map.of("furnace", 8f, "frozen_fringe", 0f),
            Map.of(), Set.of(), Set.of(), Set.of());
    private static final PhasedPlanetTrait THROAT = new PhasedPlanetTrait("throat", "c_throat", 1f, Map.of(), Map.of(), Set.of(), Set.of(), Set.of());

    static void use(PhasedPlanetTrait... traits) {
        try {
            JSONArray rows = new JSONArray();
            for (PhasedPlanetTrait trait : traits) {
                rows.put(new JSONObject().put("id", trait.id()).put("condition", trait.conditionId()).put("weight", String.valueOf(trait.weight()))
                        .put("regions", weightsText(trait.regionMultipliers())).put("anomalies", weightsText(trait.anomalyMultipliers()))
                        .put("guaranteed_regions", String.join("; ", trait.guaranteedRegions()))
                        .put("guaranteed_anomalies", String.join("; ", trait.guaranteedAnomalies()))
                        .put("excludes", String.join("; ", trait.excludes())));
            }
            PhasedPlanetTraits.register(rows, conditionId -> true);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String weightsText(Map<String, Float> weights) {
        return weights.entrySet().stream().map(entry -> entry.getKey() + ":" + entry.getValue()).collect(Collectors.joining("; "));
    }

    @Test
    void aRollNeverRepeatsOrPairsExcludedTraits() {
        use(MANTLE, FURNACE, THROAT);
        for (int seed = 0; seed < 100; seed++) {
            List<String> rolled = PhasedPlanetTraits.roll(15, "normal", List.of(), new Random(seed));
            assertEquals(new HashSet<>(rolled).size(), rolled.size());
            assertFalse(rolled.contains("c_mantle") && rolled.contains("c_furnace"));
        }
    }
}
