package exiledsector.charts.atlas;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasReachTest {

    private static final long SEED = 0xa71a5L;
    private static final String THREAT = "$encounteredThreat";

    private static AtlasRules rules() {
        List<AtlasRegion> regions = List.of(
                TestAtlasRules.region(AtlasRegion.NORMAL, 5f),
                TestAtlasRules.region("graveyard", 10f),
                new AtlasRegion("expanse", 10f, 0, "", THREAT, Map.of(), Map.of(), Map.of()));
        List<AtlasSpecial> specials = List.of(
                new AtlasSpecial("sensor", AtlasSpecial.Kind.SENSOR_ARRAY, AtlasSpecial.Placement.CHUNK, 1f, 1f, 6f, 1, 1f, "", "", ""),
                new AtlasSpecial("threat_infestation", AtlasSpecial.Kind.INFESTATION, AtlasSpecial.Placement.CHUNK, 1f, 1f, 2.5f, 1, 1f, "", THREAT, ""),
                new AtlasSpecial("bastion", AtlasSpecial.Kind.BASTION, AtlasSpecial.Placement.FIXED, 0f, 1f, 0f, 3, 25f, "", "", ""));
        return TestAtlasRules.over(regions).voidRule(new AtlasAnomalyChance(0.5f, 0f, 0.5f)).specials(specials).build();
    }

    private static AtlasGenerator generator(AtlasState state, Set<String> flags) {
        return new AtlasGenerator(SEED, rules(), new AtlasUnlocks(modId -> false, flags), AtlasEffects.NONE, state);
    }

    @Test
    void theOriginsLaneNeighboursAreReachableAndCompletingOneOpensItsOwn() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state, Set.of());

        Set<AtlasCell> reachable = AtlasReach.reachable(generator, state);
        assertEquals(new HashSet<>(generator.lanes(AtlasCell.ORIGIN)), reachable);

        AtlasCell next = reachable.iterator().next();
        state.add(next, AtlasState.COMPLETED);
        Set<AtlasCell> after = AtlasReach.reachable(generator, state);

        assertFalse(after.contains(next));
        assertTrue(after.containsAll(generator.lanes(next).stream().filter(cell -> !state.isCompleted(cell)).toList()));
    }
}
