package exiledsector.charts.atlas;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasGeneratorTest {

    private static final long SEED = 0x5eedL;
    private static final int SCAN_RADIUS = 30;
    private static final String THREAT_FLAG = "$encounteredThreat";
    private static final String RAT = "assortment_of_things";

    private static AtlasRegion region(String id, float weight, int minSteps, String requiredMod, String unlock, Map<String, Float> factions,
                                      Map<String, Float> markers) {
        return new AtlasRegion(id, weight, minSteps, requiredMod, unlock, Map.of(), factions, markers);
    }

    private static final List<AtlasRegion> REGIONS = List.of(
            region(AtlasRegion.NORMAL, 10f, 0, "", "", Map.of(), Map.of()),
            region("graveyard", 10f, 0, "", "", Map.of("derelict", 4f, "pirates", 2f, "independent", 1f), Map.of()),
            region("badlands", 8f, 0, "", "", Map.of("pirates", 1f), Map.of("relay", 3f)),
            region("collapsed", 4f, 10, "", "", Map.of(), Map.of("black_hole", 5f)),
            region("rift", 3f, 12, RAT, "", Map.of(), Map.of()),
            region("expanse", 3f, 0, "", THREAT_FLAG, Map.of("remnant", 1f), Map.of()));

    private static final List<AtlasSpecial> SPECIALS = List.of(
            new AtlasSpecial("sensor", AtlasSpecial.Kind.SENSOR_ARRAY, AtlasSpecial.Placement.CHUNK, 0.5f, 4f, 6f, 1, 1f, "", "", ""),
            new AtlasSpecial("nexus", AtlasSpecial.Kind.INFESTATION, AtlasSpecial.Placement.CHUNK, 0.3f, 6f, 2.5f, 1, 1f, "", "", ""),
            new AtlasSpecial("bastion", AtlasSpecial.Kind.BASTION, AtlasSpecial.Placement.FIXED, 0f, 1f, 0f, 3, 25f, "", "", ""));

    private static AtlasRules rules(List<AtlasRegion> regions) {
        return TestAtlasRules.over(regions)
                .layoutWeights(Map.of("compact", 1f, "sprawling", 2f, "ringed", 1f))
                .factionWeights(Map.of("pirates", 5f, "hegemony", 3f, "remnant", 2f, "derelict", 2f, "independent", 1f))
                .voidRule(new AtlasAnomalyChance(0.5f, 0f, 0.5f))
                .anomalyRule(new AtlasAnomalyChance(0.15f, 0.01f, 0.5f))
                .specials(SPECIALS)
                .anomalies(List.of(new AtlasAnomalyCandidate("relay", 1f, "", false, Set.of(), null, null, Set.of()), new AtlasAnomalyCandidate("hunter", 1f, "", false, Set.of(), null, null, Set.of()),
                        new AtlasAnomalyCandidate("black_hole", 1f, "", true, Set.of(), null, null, Set.of()), new AtlasAnomalyCandidate("flares", 1f, "", false, Set.of(), null, null, Set.of())))
                .build();
    }

    private static AtlasRules rules() {
        return rules(REGIONS);
    }

    private static AtlasGenerator generator(AtlasRules rules) {
        return new AtlasGenerator(SEED, rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, TestAtlasRules.NO_MEMORY);
    }

    private static AtlasRules withAnomalies(AtlasRules rules, List<AtlasAnomalyCandidate> anomalies) {
        return withAnomalies(rules, rules.anomalyRule(), anomalies);
    }

    private static AtlasRules withAnomalies(AtlasRules rules, AtlasAnomalyChance anomalyRule, List<AtlasAnomalyCandidate> anomalies) {
        return new AtlasRules(rules.regions(), rules.layoutWeights(), rules.factionWeights(), rules.voidRule(),
                anomalyRule, rules.specials(), anomalies);
    }

    private static List<AtlasNode> scan(AtlasGenerator generator) {
        List<AtlasNode> nodes = new ArrayList<>();
        for (AtlasCell cell : AtlasCell.ORIGIN.around(SCAN_RADIUS)) {
            nodes.add(generator.node(cell));
        }
        return nodes;
    }

    private static AtlasRegion sized(String id, float size, float density) {
        return new AtlasRegion(id, 1f, 0, "", "", Map.of(), Map.of(), Map.of(), AtlasRegion.NO_MAX_STEPS, 0f, size, density, Map.of());
    }

    private static boolean inside(AtlasCell cell, int radius) {
        return Math.abs(cell.gridX()) <= radius && Math.abs(cell.gridY()) <= radius;
    }

    @Test
    void lanesAreMutualShortAndReachEverySystemFromTheOrigin() {
        AtlasGenerator generator = generator(rules());
        Set<AtlasCell> systems = new HashSet<>();
        int laneEnds = 0;
        for (AtlasNode node : scan(generator)) {
            if (node.isVoid()) {
                assertTrue(generator.lanes(node.cell()).isEmpty());
                continue;
            }
            systems.add(node.cell());
            for (AtlasCell other : generator.lanes(node.cell())) {
                laneEnds++;
                assertTrue(generator.lanes(other).contains(node.cell()), node.cell() + " and " + other + " disagree");
                float length = (float) distance(generator, node.cell(), other);
                assertTrue(length < AtlasGenerator.LONGEST_LANE);
            }
        }
        Set<AtlasCell> reached = new HashSet<>(List.of(AtlasCell.ORIGIN));
        ArrayDeque<AtlasCell> frontier = new ArrayDeque<>(reached);
        while (!frontier.isEmpty()) {
            for (AtlasCell next : generator.lanes(frontier.poll())) {
                if (systems.contains(next) && reached.add(next)) {
                    frontier.add(next);
                }
            }
        }
        float averageLanes = (float) laneEnds / systems.size();

        for (AtlasCell system : systems) {
            if (inside(system, SCAN_RADIUS - 6)) {
                assertTrue(reached.contains(system), system + " is cut off");
            }
        }
        assertTrue(averageLanes > 2.2f && averageLanes < 3.5f, "average lanes " + averageLanes);
    }

    private static double distance(AtlasGenerator generator, AtlasCell from, AtlasCell to) {
        return Math.hypot(generator.mapX(to) - generator.mapX(from), generator.mapY(to) - generator.mapY(from));
    }

    @Test
    void resultsDoNotDependOnQueryOrderOrCacheEvictions() {
        List<AtlasCell> area = AtlasCell.ORIGIN.around(10);
        AtlasGenerator ordered = generator(rules());
        Map<AtlasCell, AtlasNode> expected = new HashMap<>();
        area.forEach(cell -> expected.put(cell, ordered.node(cell)));
        AtlasGenerator shuffled = generator(rules());
        Random random = new Random(7);
        List<AtlasCell> order = new ArrayList<>(area);
        Collections.shuffle(order, random);
        for (int index = 0; index < order.size(); index++) {
            if (index % 2 == 0) {
                shuffled.node(new AtlasCell(random.nextInt(2000) - 1000, random.nextInt(2000) - 1000));
            }
            AtlasCell cell = order.get(index);
            assertEquals(expected.get(cell), shuffled.node(cell), cell.toString());
        }
    }

    @Test
    void revealedSpaceKeepsItsSystemsSpecialsAndLanesWhenAnUnlockArrives() {
        List<AtlasRegion> regions = List.of(sized(AtlasRegion.NORMAL, 0.5f, 0.3f),
                new AtlasRegion("dense", 1f, 0, "", "", Map.of(), Map.of(), Map.of(), AtlasRegion.NO_MAX_STEPS, 0f, 1.5f, 1f, Map.of(), 0.3f, 0.7f),
                new AtlasRegion("sparse", 1f, 0, "", "", Map.of(), Map.of(), Map.of(), AtlasRegion.NO_MAX_STEPS, 0f, 1f, 0.5f, Map.of(), 0f, 0.7f),
                new AtlasRegion("expanse", 4f, 0, "", THREAT_FLAG, Map.of(), Map.of(), Map.of(), AtlasRegion.NO_MAX_STEPS, 0f, 2f, 0.1f, Map.of(), 0.5f,
                        0.9f),
                new AtlasRegion("rift", 4f, 0, RAT, "", Map.of(), Map.of(), Map.of(), AtlasRegion.NO_MAX_STEPS, 0f, 0.5f, 1f, Map.of(), 0.2f, 0.9f));
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator before = generator(rules(regions));
        List<AtlasCell> revealed = AtlasCell.ORIGIN.around(12);
        state.recordReveal(before, revealed);
        AtlasGenerator after = new AtlasGenerator(SEED, rules(regions), new AtlasUnlocks(RAT::equals, Set.of(THREAT_FLAG)), AtlasEffects.NONE, state);
        AtlasGenerator fresh = new AtlasGenerator(SEED, rules(regions), new AtlasUnlocks(RAT::equals, Set.of(THREAT_FLAG)), AtlasEffects.NONE, TestAtlasRules.NO_MEMORY);
        int changedElsewhere = 0;

        for (AtlasCell cell : revealed) {
            assertEquals(before.isVoid(cell), after.isVoid(cell), cell + " void");
            assertEquals(before.lanes(cell), after.lanes(cell), cell + " lanes");
            assertEquals(before.specialAt(cell), after.specialAt(cell), cell + " special");
            assertEquals(before.infestationSource(cell), after.infestationSource(cell), cell + " infestation");
            assertEquals(before.biomeOf(cell), after.biomeOf(cell), cell + " biome");
            changedElsewhere += before.isVoid(cell) != fresh.isVoid(cell) ? 1 : 0;
        }
        assertTrue(changedElsewhere > 0);
    }

    @Test
    void aNodeRollsSeveralAnomaliesButNeverTwoThatConflict() {
        List<AtlasAnomalyCandidate> anomalies = List.of(new AtlasAnomalyCandidate("relay", 1f, "", false, Set.of(), null, null, Set.of()),
                new AtlasAnomalyCandidate("hunter", 1f, "", false, Set.of("relay"), null, null, Set.of()), new AtlasAnomalyCandidate("flares", 1f, "", false, Set.of(), null, null, Set.of()),
                new AtlasAnomalyCandidate("black_hole", 1f, "", true, Set.of(), null, null, Set.of()), new AtlasAnomalyCandidate("neutron", 1f, "", true, Set.of(), null, null, Set.of()));
        int several = 0;
        int hunters = 0;
        int neutrons = 0;
        for (AtlasNode node : scan(generator(withAnomalies(rules(), new AtlasAnomalyChance(0.6f, 0f, 0.6f), anomalies)))) {
            List<String> ids = node.anomalyIds();
            several += ids.size() >= 3 ? 1 : 0;
            hunters += ids.contains("hunter") ? 1 : 0;
            neutrons += ids.contains("neutron") ? 1 : 0;
            assertFalse(ids.contains("relay") && ids.contains("hunter"), node.cell().toString());
            assertFalse(ids.contains("black_hole") && ids.contains("neutron"), node.cell().toString());
            assertEquals(ids.size(), Set.copyOf(ids).size());
        }

        assertTrue(several > 0);
        assertTrue(hunters > 0);
        assertTrue(neutrons > 0);
    }
}
