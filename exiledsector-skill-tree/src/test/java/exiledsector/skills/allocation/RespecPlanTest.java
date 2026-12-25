package exiledsector.skills.allocation;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.TestTrees;
import exiledsector.skills.shiptree.TreeReach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RespecPlanTest {

    private static SkillNode node(String id, String... prerequisiteIds) {
        return unregistered(id, type(id, SkillTier.SMALL).build(), prerequisiteIds);
    }

    private static SkillNode root(String id) {
        return unregistered(id, type(id, SkillTier.ROOT).build());
    }

    private static SkillNode wormhole(String id, String pairedNodeId, String... prerequisiteIds) {
        return TestTrees.wormhole(id, type(id + "_type", SkillTier.WORMHOLE).build(), pairedNodeId, prerequisiteIds);
    }

    private static List<String> ids(List<SkillNode> nodes) {
        return nodes.stream().map(SkillNode::getId).toList();
    }

    private static void assertEachStepIsAllowed(ShipSkillData data, SkillTreeTopology topology, List<SkillNode> plan) {
        for (SkillNode step : plan.subList(0, plan.size() - 1)) {
            if (!data.isAllocated(step.getId())) {
                continue;
            }
            assertTrue(TreeReach.canDeallocate(data, step, topology, "root"), "removing " + step.getId() + " would strand other nodes");
            ShipTrees.deallocate(data, step);
        }
    }

    @Test
    void theSelectedNodesDependentsAreRemovedFarthestFirstAndTheSelectedNodeLast() {
        SkillNode root = root("root");
        SkillNode a = node("a", "root");
        SkillNode b = node("b", "a");
        SkillNode c = node("c", "b");
        SkillNode d = node("d", "a");
        SkillNode e = node("e", "root");
        SkillTreeTopology topology = SkillTreeTopology.of(List.of(root, a, b, c, d, e));
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        for (SkillNode allocated : List.of(a, b, c, d, e)) {
            ShipTrees.allocate(data, allocated, 1);
        }

        List<SkillNode> plan = RespecPlan.of(data, topology, "root", a);

        assertEquals(List.of("c", "b", "d", "a"), ids(plan));
        assertEachStepIsAllowed(data, topology, plan);
    }

    @Test
    void aNodeStillReachableAnotherWayIsLeftAlone() {
        SkillNode root = root("root");
        SkillNode a = node("a", "root");
        SkillNode b = node("b", "root");
        SkillNode shared = node("shared", "a", "b");
        SkillTreeTopology topology = SkillTreeTopology.of(List.of(root, a, b, shared));
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        for (SkillNode allocated : List.of(a, b, shared)) {
            ShipTrees.allocate(data, allocated, 1);
        }

        assertEquals(List.of("a"), ids(RespecPlan.of(data, topology, "root", a)));
    }

    @Test
    void aWormholePairIsRemovedOnceAfterEverythingBeyondIt() {
        SkillNode root = root("root");
        SkillNode p = node("p", "root");
        SkillNode near = wormhole("near", "far", "p", "far");
        SkillNode far = wormhole("far", "near", "near");
        SkillNode x = node("x", "far");
        SkillNode y = node("y", "x");
        SkillTreeTopology topology = SkillTreeTopology.of(List.of(root, p, near, far, x, y));
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, p, 1);
        ShipTrees.allocate(data, near, 1);
        ShipTrees.allocate(data, x, 1);
        ShipTrees.allocate(data, y, 1);

        List<SkillNode> plan = RespecPlan.of(data, topology, "root", p);

        assertEquals(List.of("y", "x", "far", "p"), ids(plan));
        assertEachStepIsAllowed(data, topology, plan);
    }

    @Test
    void selectingTheStartingRootPlansEveryOtherNodeThenTheRoot() {
        SkillNode root = root("root");
        SkillNode a = node("a", "root");
        SkillNode b = node("b", "a");
        SkillNode e = node("e", "root");
        SkillTreeTopology topology = SkillTreeTopology.of(List.of(root, a, b, e));
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        for (SkillNode allocated : List.of(a, b, e)) {
            ShipTrees.allocate(data, allocated, 1);
        }

        List<SkillNode> plan = RespecPlan.of(data, topology, "root", root);

        assertEquals(List.of("b", "a", "e", "root"), ids(plan));
        assertEachStepIsAllowed(data, topology, plan);
        assertTrue(StartingRoots.canUnchoose(data));
    }

    @Test
    void aNodeThatIsNotAllocatedHasNoPlan() {
        SkillNode root = root("root");
        SkillNode a = node("a", "root");
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);

        assertEquals(List.of(), RespecPlan.of(data, SkillTreeTopology.of(List.of(root, a)), "root", a));
    }
}
