package exiledsector.skills;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static exiledsector.skills.TestTrees.wormhole;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSkillDataTest {

    private static final int AMPLE_BUDGET = 100;
    private static final int AMPLE_NODE_CAP = 1000;

    private static AllocationCheck gate(ShipSkillData data, Collection<SkillNode> allNodes, String rootId, int totalOp, int opCost,
                                       int maxAllocatedNodes) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.of(data,
                ShipFactsFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), null, null);
        return new AllocationCheck(data, SkillTreeTopology.of(allNodes), rootId, new AllocationCheck.Budget(totalOp, opCost, maxAllocatedNodes),
                eligibility);
    }

    private static boolean canDeallocate(ShipSkillData data, SkillNode node, Collection<SkillNode> allNodes, String rootId) {
        return ShipTrees.canDeallocate(data, node, SkillTreeTopology.of(allNodes), rootId);
    }

    private static boolean canAllocate(ShipSkillData data, SkillNode node, String rootId, int totalOp, int opCost, int maxAllocatedNodes) {
        return gate(data, List.of(node), rootId, totalOp, opCost, maxAllocatedNodes).allocation(node).allowed();
    }

    private static SkillNode node(String id, String... prerequisiteIds) {
        return unregistered(id, type(id, id, SkillTier.SMALL).build(), prerequisiteIds);
    }

    private static SkillNode rootNode(String id, String... prerequisiteIds) {
        return unregistered(id, type(id, id, SkillTier.ROOT).build(), prerequisiteIds);
    }

    private static SkillNode wormholeNode(String id, String pairedNodeId, String... prerequisiteIds) {
        return wormhole(id, type(id + "_type", id, SkillTier.WORMHOLE).build(), pairedNodeId, prerequisiteIds);
    }

    @Test
    void spentOpPricesEveryPaidNodeAtTheCurrentCostSoRefundsNeverDrift() {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, rootNode("root_low_tech_1"));
        SkillNode a = node("a");
        SkillNode b = node("b");
        ShipTrees.allocate(data, a, 1);
        ShipTrees.allocate(data, b, 1);
        data.addFreeAllocation();
        ShipTrees.allocate(data, node("c"), 1);

        assertEquals(2, ShipTrees.getSpentOp(data, 1));
        assertEquals(6, ShipTrees.getSpentOp(data, 3));

        ShipTrees.deallocate(data, a);
        assertEquals(3, ShipTrees.getSpentOp(data, 3));
        ShipTrees.deallocate(data, b);
        assertEquals(0, ShipTrees.getSpentOp(data, 3));
        assertEquals(0, ShipTrees.getSpentOp(data, 1));
    }

    /*
     * @sps ship-tree.op-budget
     * @what Check the last available OP and how an exhausted budget treats paid and free nodes.
     * @params none
     * @sideEffects Allocates one node on a fresh ship record.
     * @throws AssertionError - The budget rejects an affordable node or allows an unaffordable one.
     */
    @Test
    void allocationAllowsTheLastOpAndZeroCostNodes() {
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, node("a"), 1);
        SkillNode paid = node("b");

        assertAll("OP boundary",
                () -> assertTrue(canAllocate(data, paid, null, 2, 1, AMPLE_NODE_CAP), "last OP"),
                () -> assertFalse(canAllocate(data, paid, null, 1, 1, AMPLE_NODE_CAP), "budget exhausted"),
                () -> assertTrue(canAllocate(data, rootNode("root_low_tech_1"), null, 1, 0, AMPLE_NODE_CAP), "zero price per node"),
                () -> assertTrue(canAllocate(data, rootNode("root_low_tech_1"), "root_low_tech_1", 1, 1, AMPLE_NODE_CAP),
                        "free starting root at exhausted budget"));
    }

    @Test
    void reproduceReportedLoopLockup() {
        SkillNode rootLowTech = unregistered("root_low_tech_1", type("root_low_tech", "Root Low Tech", SkillTier.ROOT).build(),
                "small_logistics_optional_11", "small_logistics_optional_31", "small_logistics_optional_14", "affinity_34");
        SkillNode n3 = node("small_logistics_optional_3", "root_high_tech_1", "small_logistics_optional_6", "small_logistics_optional_24");
        SkillNode n6 = node("small_logistics_optional_6", "small_logistics_optional_8", "small_logistics_optional_3");
        SkillNode n8 = node("small_logistics_optional_8", "small_logistics_optional_6", "small_logistics_optional_12");
        SkillNode n12 = node("small_logistics_optional_12", "small_logistics_optional_8", "small_logistics_optional_11");
        SkillNode n11 = node("small_logistics_optional_11", "root_low_tech_1", "small_logistics_optional_26", "small_logistics_optional_12");
        SkillNode n5 = node("small_logistics_optional_5", "small_logistics_optional_7", "small_logistics_optional_25");
        SkillNode n7 = node("small_logistics_optional_7", "small_logistics_optional_5", "small_logistics_optional_10", "survey_cost_reduction_1");
        SkillNode n9 = node("small_logistics_optional_9", "small_logistics_optional_13", "small_logistics_optional_25");
        SkillNode n10 = node("small_logistics_optional_10", "small_logistics_optional_7", "root_high_tech_1", "sensor_strength_2", "small_logistics_optional_23");
        SkillNode n13 = node("small_logistics_optional_13", "small_logistics_optional_9", "small_logistics_optional_14", "cargo_capacity_2", "fuel_2");
        SkillNode n14 = node("small_logistics_optional_14", "small_logistics_optional_13", "root_low_tech_1", "small_logistics_optional_22");
        SkillNode n25 = node("small_logistics_optional_25", "small_logistics_optional_4", "small_logistics_optional_9", "small_logistics_optional_5", "operations_center_1", "efficiency_overhaul_1", "converted_fighter_bay_1");

        List<SkillNode> allNodes = List.of(rootLowTech, n3, n6, n8, n12, n11, n5, n7, n9, n10, n13, n14, n25);

        ShipSkillData data = new ShipSkillData();
        String satisfiedRootId = "root_high_tech_1";
        for (SkillNode n : List.of(n10, n7, n5, n25, n9, n13, n14, rootLowTech, n11, n12, n8, n6, n3)) {
            assertTrue(canAllocate(data, n, satisfiedRootId, AMPLE_BUDGET, 1, AMPLE_NODE_CAP), "expected to be able to allocate " + n.getId());
            ShipTrees.allocate(data, n, 1);
        }

        for (SkillNode n : allNodes) {
            assertTrue(canDeallocate(data, n, allNodes, satisfiedRootId),
                    "expected " + n.getId() + " to be deallocatable (ring has two independent paths to root_high_tech_1)");
        }
    }

    @Test
    void reproduceReportedAcceleratedShieldsWheelLockup() {
        SkillNode hub = node("accelerated_shields_1", "shield_raise_rate_1", "shield_turn_rate_1");
        SkillNode raise1 = node("shield_raise_rate_1", "shield_raise_rate_2", "accelerated_shields_1");
        SkillNode raise2 = node("shield_raise_rate_2", "shield_raise_rate_1", "shield_raise_rate_or_shield_turn_rate_1");
        SkillNode bridge = node("shield_raise_rate_or_shield_turn_rate_1", "affinity_25", "shield_raise_rate_2", "shield_turn_rate_2");
        SkillNode turn2 = node("shield_turn_rate_2", "shield_turn_rate_1", "shield_raise_rate_or_shield_turn_rate_1");
        SkillNode turn1 = node("shield_turn_rate_1", "shield_turn_rate_2", "accelerated_shields_1");

        List<SkillNode> ring = List.of(hub, raise1, raise2, bridge, turn2, turn1);

        ShipSkillData data = new ShipSkillData();
        for (SkillNode n : ring) {
            ShipTrees.allocate(data, n, 1);
        }

        for (SkillNode n : ring) {
            if (n == bridge) continue;
            assertTrue(canDeallocate(data, n, ring, "affinity_25"),
                    "expected " + n.getId() + " to be deallocatable");
        }
        assertFalse(canDeallocate(data, bridge, ring, "affinity_25"),
                "shield_raise_rate_or_shield_turn_rate_1 is the ring's sole bridge and must stay blocked while the rest of the ring is allocated");
    }

    @Test
    void selectingAnotherOptionOnAnAlreadyAllocatedNodeDoesNotChargeAnotherOpCost() {
        ShipSkillData data = new ShipSkillData();
        SkillNode slot = node("slot_1");
        SkillType hullOption = type("hull", "Hull", SkillTier.SMALL).build();
        SkillType armorOption = type("armor", "Armor", SkillTier.SMALL).build();
        SkillTree.registerType(hullOption);
        SkillTree.registerType(armorOption);
        ShipTrees.selectOption(data, slot, hullOption, 1);

        ShipTrees.selectOption(data, slot, armorOption, 1);

        assertTrue(data.isAllocated("slot_1"));
        assertEquals("armor", data.getChoiceSelection("slot_1"));
        assertEquals(1, ShipTrees.getSpentOp(data, 1));
    }

    @Test
    void deallocatingReturnsOpBeforeFreeAllocationsWhicheverNodeIsRemoved() {
        ShipSkillData data = new ShipSkillData();
        data.addFreeAllocation();
        SkillNode a = node("a");
        SkillNode b = node("b");
        SkillNode c = node("c");
        ShipTrees.allocate(data, a, 3);
        ShipTrees.allocate(data, b, 3);
        ShipTrees.allocate(data, c, 3);

        ShipTrees.deallocate(data, a);

        assertEquals(0, data.getBankedFreeAllocations());
        assertEquals(3, ShipTrees.getSpentOp(data, 3));

        ShipTrees.deallocate(data, b);

        assertEquals(0, data.getBankedFreeAllocations());
        assertEquals(0, ShipTrees.getSpentOp(data, 3));

        ShipTrees.deallocate(data, c);

        assertEquals(1, data.getBankedFreeAllocations());
        assertEquals(0, ShipTrees.getSpentOp(data, 3));
    }

    /*
     * @sps ship-tree.wormhole-paid-end
     * @what Verify that each paid-end removal clears both ends and restores OP without minting free credits.
     * @params none
     * @sideEffects Allocates and removes the same pair three times on a fresh ship record.
     * @throws AssertionError - A cycle leaves an allocation, OP cost or banked credit behind.
     */
    @Test
    void repeatedlyAllocatingAndDeallocatingAWormholePairNeverMintsFreeAllocationCredits() {
        ShipSkillData data = new ShipSkillData();
        SkillNode a = wormholeNode("wormhole_a", "wormhole_b");

        for (int i = 0; i < 3; i++) {
            ShipTrees.allocate(data, a, 3);
            ShipTrees.deallocate(data, a);

            assertAll("wormhole cycle " + (i + 1),
                    () -> assertFalse(data.isAllocated("wormhole_a"), "entrance"),
                    () -> assertFalse(data.isAllocated("wormhole_b"), "companion"),
                    () -> assertEquals(0, ShipTrees.getSpentOp(data, 3), "OP"),
                    () -> assertEquals(0, data.getBankedFreeAllocations(), "credits"));
        }
    }

    @Test
    void canDeallocateIsFalseWhenAChildOnlyReachesTheRootThroughTheOtherEndOfTheWormholePair() {
        ShipSkillData data = new ShipSkillData();
        SkillNode a = wormholeNode("wormhole_a", "wormhole_b");
        SkillNode b = wormholeNode("wormhole_b", "wormhole_a");
        SkillNode child = node("child", "wormhole_b");
        ShipTrees.allocate(data, a, 1);
        ShipTrees.allocate(data, child, 1);

        assertFalse(canDeallocate(data, a, List.of(a, b, child), null));
        assertFalse(canDeallocate(data, b, List.of(a, b, child), null));
    }

    @Test
    void aLegacySaveAdoptsItsFirstAllocatedRootAsTheStartingRoot() {
        SkillNode autoAllocated = rootNode("root_a");
        SkillNode reachedLater = rootNode("root_b", "small");
        SkillNode small = node("small", "root_a");
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, autoAllocated, 0);
        ShipTrees.allocate(data, small, 1);
        ShipTrees.allocate(data, reachedLater, 0);

        assertEquals("root_a", ShipTrees.resolveStartingRootId(data, List.of(reachedLater, small, autoAllocated)));
        assertFalse(ShipTrees.chooseStartingRoot(data, reachedLater));
    }

    @Test
    void nodesInAHiddenVolumeAreKeptDormantAndTakeNoOrdnancePointsOrSlots() {
        SkillNode root = rootNode("root");
        SkillNode bridge = node("bridge", "root");
        SkillNode hidden = node("hidden", "bridge");
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, bridge, 3);
        ShipTrees.allocate(data, hidden, 3);
        Map<String, SkillNode> declared = Map.of("root", root, "bridge", bridge, "hidden", hidden);
        Map<String, SkillNode> shown = Map.of("root", root, "bridge", bridge);

        assertEquals(List.of(), ShipTrees.forgetUnknownNodes(data, shown, declared, Map.of()));

        assertEquals(List.of("root", "bridge"), List.copyOf(data.getAllocatedNodeIds()));
        assertEquals(Set.of("hidden"), data.getDormantNodeIds());
        assertEquals(3, ShipTrees.getSpentOp(data, 3));
        assertEquals(List.of(), DormantNodes.wakeDormantNodes(data, shown, 10, dormantNode -> true));
        assertEquals(Set.of("hidden"), data.getDormantNodeIds());

        assertEquals(List.of(), DormantNodes.wakeDormantNodes(data, declared, 10, dormantNode -> true));
        assertTrue(data.isAllocated("hidden"));
        assertTrue(data.getDormantNodeIds().isEmpty());
        assertEquals(6, ShipTrees.getSpentOp(data, 3));
    }

    @Test
    void dormantNodesThatNoLongerConnectOrFitAreReleasedWithTheirFreeCredits() {
        SkillNode root = rootNode("root");
        SkillNode bridge = node("bridge", "root");
        SkillNode first = node("first", "bridge");
        SkillNode second = node("second", "first");
        SkillNode filler = node("filler", "root");
        Map<String, SkillNode> declared = Map.of("root", root, "bridge", bridge, "first", first, "second", second, "filler", filler);

        ShipSkillData stranded = new ShipSkillData();
        ShipTrees.chooseStartingRoot(stranded, root);
        ShipTrees.allocate(stranded, bridge, 3);
        stranded.addFreeAllocation();
        ShipTrees.allocate(stranded, first, 3);
        ShipTrees.forgetUnknownNodes(stranded, Map.of("root", root, "bridge", bridge), declared, Map.of());
        ShipTrees.deallocate(stranded, bridge);
        assertEquals(List.of("first"), DormantNodes.wakeDormantNodes(stranded, declared, 10, dormantNode -> true));
        assertFalse(stranded.isAllocated("first"));
        assertEquals(1, stranded.getBankedFreeAllocations());

        ShipSkillData capped = new ShipSkillData();
        ShipTrees.chooseStartingRoot(capped, root);
        ShipTrees.allocate(capped, bridge, 3);
        ShipTrees.allocate(capped, first, 3);
        ShipTrees.allocate(capped, second, 3);
        ShipTrees.forgetUnknownNodes(capped, Map.of("root", root, "bridge", bridge, "filler", filler), declared, Map.of());
        ShipTrees.allocate(capped, filler, 3);
        assertEquals(List.of("second"), DormantNodes.wakeDormantNodes(capped, declared, 4, dormantNode -> true));
        assertEquals(List.of("root", "bridge", "filler", "first"), List.copyOf(capped.getAllocatedNodeIds()));
    }

    @Test
    void aShipWhoseStartingRootIsGoneOrNoLongerARootIsResetButKeepsItsProgress() {
        SkillNode root = rootNode("root");
        SkillNode child = node("child", "root");
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        data.addFreeAllocation();
        ShipTrees.allocate(data, child, 3);
        data.incrementLevel();

        assertTrue(ShipTrees.hasLostStartingRoot(data, Map.of("child", child)));
        assertTrue(ShipTrees.hasLostStartingRoot(data, Map.of("root", node("root"), "child", child)));
        assertEquals(List.of("root", "child"), ShipTrees.resetAllocations(data));

        assertTrue(data.getAllocatedNodeIds().isEmpty());
        assertEquals(1, data.getBankedFreeAllocations());
        assertEquals(1, data.getLevel());
        assertTrue(ShipTrees.chooseStartingRoot(data, root));
    }

    private static SkillType plainType(String id) {
        return type(id, id, SkillTier.SMALL).build();
    }

    private static SkillType choiceType(String id, String... options) {
        return type(id, id, SkillTier.SMALL).choiceOptionIds(List.of(options)).build();
    }

    @Test
    void forgettingRefundsChoiceNodesWhoseChosenOptionIsNoLongerOfferedOrNoLongerExists() {
        SkillType hull = plainType("hull");
        SkillType armor = plainType("armor");
        SkillType removed = plainType("removed");
        SkillNode root = rootNode("root");
        SkillNode kept = unregistered("kept", choiceType("slot", "hull"), "root");
        SkillNode unlisted = unregistered("unlisted", choiceType("slot", "hull"), "root");
        SkillNode missingType = unregistered("missing_type", choiceType("other_slot", "removed"), "root");
        SkillNode plain = node("plain", "root");
        SkillNode unchosen = unregistered("unchosen", choiceType("slot", "hull"), "root");
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.selectOption(data, kept, hull, 3);
        ShipTrees.allocate(data, unchosen, 3);
        ShipTrees.selectOption(data, unlisted, armor, 3);
        data.addFreeAllocation();
        ShipTrees.selectOption(data, missingType, removed, 3);
        ShipTrees.allocate(data, plain, 3);
        ShipTrees.selectOption(data, plain, hull, 3);
        Map<String, SkillNode> tree = Map.of("root", root, "kept", kept, "unlisted", unlisted, "missing_type", missingType,
                "plain", plain, "unchosen", unchosen);

        assertEquals(List.of("unchosen", "unlisted", "missing_type"), ShipTrees.forgetUnknownNodes(data, tree, tree, Map.of("hull", hull, "armor", armor)));
        assertEquals(List.of("root", "kept", "plain"), List.copyOf(data.getAllocatedNodeIds()));
        assertEquals(0, data.getBankedFreeAllocations());
        assertEquals(3, ShipTrees.getSpentOp(data, 3));
        assertEquals("hull", data.getChoiceSelection("kept"));
        assertNull(data.getChoiceSelection("plain"));
    }
}
