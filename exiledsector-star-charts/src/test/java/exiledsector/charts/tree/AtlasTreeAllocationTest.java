package exiledsector.charts.tree;

import exiledsector.skills.layout.TreeTopology;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasTreeAllocationTest {

    private final TreeTopology<AtlasTreeNode> topology = AtlasTreeFixtures.data().topology();

    private AtlasTreeAllocation allocation(String... storedIds) {
        return AtlasTreeAllocation.of(topology, List.of(storedIds));
    }

    private AtlasTreeNode node(String id) {
        return topology.node(id);
    }

    @Test
    void storedNodesCutOffFromTheRootOrUnknownAreDropped() {
        AtlasTreeAllocation allocation = allocation("a", "c", "missing", "root");

        assertEquals(Set.of("a"), allocation.storedNodeIds());
    }

    @Test
    void refundingABranchAlsoDropsEveryNodeThatLosesItsWayBackToTheRoot() {
        AtlasTreeAllocation allocation = allocation("a", "b", "c", "d");

        assertTrue(allocation.canRefundBranch(node("a")));
        assertEquals(Set.of(), allocation.withoutBranch(node("a")).storedNodeIds());
        assertEquals(Set.of("a", "b", "d"), allocation.withoutBranch(node("c")).storedNodeIds());
        assertEquals(Set.of("a", "d"), allocation.withoutBranch(node("b")).storedNodeIds());
        assertFalse(allocation.canRefundBranch(node("root")));
        assertFalse(allocation.canRefundBranch(node("e")));
        assertEquals(Set.of("a", "b", "c", "d"), allocation.storedNodeIds());
    }
}
