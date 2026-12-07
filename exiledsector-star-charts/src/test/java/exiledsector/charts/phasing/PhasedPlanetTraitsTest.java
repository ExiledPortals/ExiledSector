package exiledsector.charts.phasing;

import exiledsector.ProjectFiles;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhasedPlanetTraitsTest {

    private static final PhasedPlanetTrait MANTLE = new PhasedPlanetTrait("mantle", "c_mantle", 1f, Map.of(), Map.of("neutron_star", 10f),
            Set.of(), Set.of(), Set.of("furnace"));
    private static final PhasedPlanetTrait FURNACE = new PhasedPlanetTrait("furnace", "c_furnace", 1f, Map.of("furnace", 8f, "frozen_fringe", 0f),
            Map.of(), Set.of(), Set.of(), Set.of());
    private static final PhasedPlanetTrait THROAT = new PhasedPlanetTrait("throat", "c_throat", 1f, Map.of(), Map.of(), Set.of(), Set.of(), Set.of());
    private static final PhasedPlanetTrait NEUTRON_ONLY_MANTLE = new PhasedPlanetTrait("mantle", "c_mantle", 0f, Map.of(), Map.of(),
            Set.of(), Set.of("neutron_star"), Set.of("furnace"));
    private static final PhasedPlanetTrait FURNACE_ONLY_HEART = new PhasedPlanetTrait("furnace", "c_furnace", 0f, Map.of(), Map.of(),
            Set.of("furnace"), Set.of(), Set.of());
    private static final PhasedPlanetTrait FURNACE_ONLY_VENTS = new PhasedPlanetTrait("vents", "c_vents", 0f, Map.of(), Map.of(),
            Set.of("furnace"), Set.of(), Set.of());
    private static final List<String> THREE_PLANETS = List.of("planet_a", "planet_b", "planet_c");

    private static JSONArray shippedRows(String dataPath) throws Exception {
        String csv = Files.readString(ProjectFiles.projectRoot().resolve(dataPath), StandardCharsets.UTF_8);
        return CDL.toJSONArray(csv.replace("\r\n", "\n"));
    }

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
    void regionAndAnomalyMultipliersScaleTheWeight() {
        assertEquals(1f, MANTLE.weightFor("normal", List.of()));
        assertEquals(10f, MANTLE.weightFor("normal", List.of("neutron_star", "black_hole")));
        assertEquals(8f, FURNACE.weightFor("furnace", null));
        assertEquals(0f, FURNACE.weightFor("frozen_fringe", List.of()));
    }

    @Test
    void higherTiersRollMoreTraits() {
        assertEquals(0, PhasedPlanetTraits.fewestFor(1));
        assertEquals(0, PhasedPlanetTraits.fewestFor(PhasedPlanetTraits.FIRST_MIDDLE_TIER - 1));
        assertEquals(1, PhasedPlanetTraits.fewestFor(PhasedPlanetTraits.FIRST_MIDDLE_TIER));
        assertEquals(1, PhasedPlanetTraits.fewestFor(PhasedPlanetTraits.FIRST_HIGH_TIER - 1));
        assertEquals(2, PhasedPlanetTraits.fewestFor(PhasedPlanetTraits.FIRST_HIGH_TIER));
        Random random = new Random(3);
        for (int roll = 0; roll < 50; roll++) {
            int count = PhasedPlanetTraits.countFor(PhasedPlanetTraits.FIRST_HIGH_TIER + 1, random);
            assertTrue(count == 2 || count == 3);
        }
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

    @Test
    void aRegionWithZeroWeightNeverRollsTheTrait() {
        use(FURNACE, THROAT);
        for (int seed = 0; seed < 50; seed++) {
            assertFalse(PhasedPlanetTraits.roll(15, "frozen_fringe", List.of(), new Random(seed)).contains("c_furnace"));
        }
    }

    private static long planetsWith(Map<String, List<String>> traitsByPlanet, String conditionId) {
        return traitsByPlanet.values().stream().filter(traits -> traits.contains(conditionId)).count();
    }

    @Test
    void aGuaranteedTraitIsOnOnePlanetOfEverySystemInItsBiome() {
        use(FURNACE_ONLY_HEART, THROAT);
        for (int seed = 0; seed < 50; seed++) {
            Map<String, List<String>> traitsByPlanet = PhasedPlanetTraits.assign(THREE_PLANETS, 1, "furnace", List.of(), new Random(seed));

            assertEquals(THREE_PLANETS, List.copyOf(traitsByPlanet.keySet()));
            assertEquals(1, planetsWith(traitsByPlanet, "c_furnace"));
        }
    }

    @Test
    void anAnomalyGuaranteesItsTraitToo() {
        use(NEUTRON_ONLY_MANTLE);

        assertEquals(1, planetsWith(PhasedPlanetTraits.assign(THREE_PLANETS, 1, "normal", List.of("neutron_star"), new Random(4)), "c_mantle"));
        assertEquals(0, planetsWith(PhasedPlanetTraits.assign(THREE_PLANETS, 15, "normal", List.of("black_hole"), new Random(4)), "c_mantle"));
    }

    @Test
    void guaranteedTraitsGoOnDifferentPlanetsSoExclusionsNeverBlockThem() {
        use(NEUTRON_ONLY_MANTLE, FURNACE_ONLY_HEART);
        for (int seed = 0; seed < 50; seed++) {
            Map<String, List<String>> traitsByPlanet = PhasedPlanetTraits.assign(List.of("planet_a", "planet_b"), 1, "furnace",
                    List.of("neutron_star"), new Random(seed));

            assertEquals(1, planetsWith(traitsByPlanet, "c_mantle"));
            assertEquals(1, planetsWith(traitsByPlanet, "c_furnace"));
            assertTrue(traitsByPlanet.values().stream().allMatch(traits -> traits.size() == 1));
        }
    }

    @Test
    void withMoreGuaranteesThanPlanetsTheyShareAPlanetUnlessTheyExcludeEachOther() {
        use(FURNACE_ONLY_HEART, FURNACE_ONLY_VENTS);
        assertEquals(Map.of("planet_a", List.of("c_furnace", "c_vents")),
                PhasedPlanetTraits.assign(List.of("planet_a"), 1, "furnace", List.of(), new Random(1)));

        use(NEUTRON_ONLY_MANTLE, FURNACE_ONLY_HEART);
        assertEquals(Map.of("planet_a", List.of("c_mantle")),
                PhasedPlanetTraits.assign(List.of("planet_a"), 1, "furnace", List.of("neutron_star"), new Random(1)));
    }

    @Test
    void everyPlanetRollsItsOwnTraitsForTheTier() {
        use(MANTLE, FURNACE, THROAT);
        Map<String, List<String>> traitsByPlanet = PhasedPlanetTraits.assign(THREE_PLANETS, 12, "normal", List.of(), new Random(7));

        for (List<String> traits : traitsByPlanet.values()) {
            assertTrue(traits.size() >= 2 && traits.size() <= 3, traits.toString());
            assertFalse(traits.contains("c_mantle") && traits.contains("c_furnace"));
        }
    }

    @Test
    void rowsAreReadWithTheirMultipliersAndExclusions() throws Exception {
        JSONArray rows = new JSONArray()
                .put(new JSONObject().put("id", "mantle").put("condition", "c_mantle").put("weight", "2")
                        .put("regions", "furnace:0").put("anomalies", "neutron_star:10; black_hole:3").put("excludes", "furnace; throat")
                        .put("guaranteed_regions", "frozen_fringe").put("guaranteed_anomalies", "neutron_star; pulsar"))
                .put(new JSONObject().put("id", "furnace").put("condition", "c_furnace").put("weight", "1"))
                .put(new JSONObject().put("id", "ghost").put("condition", "c_missing").put("weight", "1"));

        List<String> problems = PhasedPlanetTraits.register(rows, Set.of("c_mantle", "c_furnace")::contains);

        assertEquals(1, problems.size());
        assertTrue(PhasedPlanetTraits.isTraitCondition("c_mantle"));
        assertTrue(PhasedPlanetTraits.isTraitCondition("c_furnace"));
        assertFalse(PhasedPlanetTraits.isTraitCondition("c_missing"));
        for (int seed = 0; seed < 50; seed++) {
            List<String> rolled = PhasedPlanetTraits.roll(15, "normal", List.of(), new Random(seed));
            assertFalse(rolled.contains("c_mantle") && rolled.contains("c_furnace"));
            assertFalse(PhasedPlanetTraits.roll(15, "furnace", List.of(), new Random(seed)).contains("c_mantle"));
            assertEquals(List.of("c_mantle"), PhasedPlanetTraits.assign(List.of("planet_a"), 1, "frozen_fringe", List.of(), new Random(seed)).get("planet_a"));
            assertEquals(List.of("c_mantle"), PhasedPlanetTraits.assign(List.of("planet_a"), 1, "normal", List.of("pulsar"), new Random(seed)).get("planet_a"));
        }
    }

    @Test
    void everyShippedTraitIsAShippedMarketCondition() throws Exception {
        Set<String> conditionIds = new HashSet<>();
        JSONArray conditions = shippedRows("data/campaign/market_conditions.csv");
        for (int index = 0; index < conditions.length(); index++) {
            conditionIds.add(conditions.getJSONObject(index).getString("id"));
        }
        assertTrue(conditionIds.contains(PhasedPlanetTraits.PHASE_DISPLACED_CONDITION_ID));

        JSONArray traitRows = shippedRows(PhasedPlanetTraits.PATH);
        List<String> problems = PhasedPlanetTraits.register(traitRows, conditionIds::contains);

        assertEquals(List.of(), problems);
        for (int index = 0; index < traitRows.length(); index++) {
            assertTrue(PhasedPlanetTraits.isTraitCondition(traitRows.getJSONObject(index).getString("condition")));
        }
    }
}
