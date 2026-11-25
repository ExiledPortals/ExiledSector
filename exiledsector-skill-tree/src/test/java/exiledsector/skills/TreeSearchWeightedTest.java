package exiledsector.skills;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.small;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@ExtendWith(ClearedSkillTreeExtension.class)
class TreeSearchWeightedTest {

    private static final double TOLERANCE = 1e-9;
    private static final Set<String> EXPENSIVE = Set.of("detour");

    private static void forkedTree() {
        small("root");
        small("detour", "root");
        small("long_1", "root");
        small("long_2", "long_1");
        small("goal", "detour", "long_2");
    }

    @Test
    void breadthFirstTakesTheShortestRoute() {
        forkedTree();

        TreeSearch search = TreeSearch.from(SkillTree.topology(), List.of("root"), node -> true);

        assertEquals(2, search.distance("goal"));
        assertEquals("detour", search.parent("goal"));
        assertEquals(2d, search.cost("goal"), TOLERANCE);
    }

    @Test
    void aWeightedSearchTakesTheCheapestRouteAndCountsItsNodes() {
        forkedTree();

        TreeSearch search = TreeSearch.weighted(SkillTree.topology(), List.of("root"), node -> true, node -> null,
                node -> EXPENSIVE.contains(node.getId()) ? 5d : 1d);

        assertEquals("long_2", search.parent("goal"));
        assertEquals(3, search.distance("goal"));
        assertEquals(3d, search.cost("goal"), TOLERANCE);
        assertEquals(5d, search.cost("detour"), TOLERANCE);
    }

    @Test
    void aWeightedSearchSkipsNodesItCannotEnter() {
        forkedTree();

        TreeSearch search = TreeSearch.weighted(SkillTree.topology(), List.of("root"), node -> !node.getId().startsWith("long"), node -> null,
                node -> 1d);

        assertEquals("detour", search.parent("goal"));
        assertFalse(search.reaches("long_2"));
    }
}
