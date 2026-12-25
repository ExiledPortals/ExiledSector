package exiledsector.persistence;

import exiledsector.skills.shiptree.ItemCostLedger;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeRepairs;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSkillDataManagerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void returnsTheSameInstanceOnRepeatedLookupsForTheSameShip() {
        ShipSkillData first = ShipSkillDataManager.get("ship-a");
        ShipSkillData second = ShipSkillDataManager.get("ship-a");

        assertSame(first, second);
    }

    private static SkillNode node(String id) {
        return TestTrees.unregistered(id, TestTrees.type(id, id, SkillTier.SMALL).build());
    }

    @Test
    void putReplacesTheStoredTreeForAShip() {
        ShipSkillData replacement = new ShipSkillData();
        ShipSkillDataManager.get("ship-a");

        ShipSkillDataManager.put("ship-a", replacement);

        assertSame(replacement, ShipSkillDataManager.get("ship-a"));
    }

    @Test
    void findLooksUpAShipWithoutCreatingARecordForIt() {
        assertNull(ShipSkillDataManager.find("temporary-copy"));

        ShipSkillData data = ShipSkillDataManager.get("ship-a");

        assertSame(data, ShipSkillDataManager.find("ship-a"));
        assertNull(ShipSkillDataManager.find("temporary-copy"));
    }

    @Test
    void aShipHasProgressOnceItHasAnyNodesOrXp() {
        ShipTrees.allocate(ShipSkillDataManager.get("allocated"), node("armor_1"), 3);
        ShipSkillDataManager.get("levelled").addXp(1f);
        ShipSkillDataManager.get("blank");

        assertTrue(ShipSkillDataManager.hasProgress("allocated"));
        assertTrue(ShipSkillDataManager.hasProgress("levelled"));
        assertFalse(ShipSkillDataManager.hasProgress("blank"));
        assertFalse(ShipSkillDataManager.hasProgress("unknown"));
    }

    @Test
    void removingBlankRecordsKeepsEveryShipWithProgress() {
        ShipSkillDataManager.get("blank-a");
        ShipSkillDataManager.get("blank-b");
        ShipSkillDataManager.get("levelled").addXp(10f);
        ShipTrees.allocate(ShipSkillDataManager.get("allocated"), node("armor_1"), 3);

        ShipSkillDataManager.removeBlankRecords();

        assertNull(ShipSkillDataManager.find("blank-a"));
        assertNull(ShipSkillDataManager.find("blank-b"));
        assertNotNull(ShipSkillDataManager.find("levelled"));
        assertNotNull(ShipSkillDataManager.find("allocated"));
    }

    private static SkillNode typedNode(String id, SkillTier tier, SkillItemCost itemCost) {
        return TestTrees.unregistered(id, TestTrees.type(id, id, tier).itemCost(itemCost).build());
    }

    @Test
    void forgettingUnknownNodesTrimsHealthyShipsAndResetsShipsWhoseRootIsGoneRefundingTheirItems() {
        SkillNode root = typedNode("root", SkillTier.ROOT, null);
        SkillNode lobster = typedNode("lobster", SkillTier.SMALL, new SkillItemCost("lobster", 50f));
        SkillNode removedRoot = typedNode("removed_root", SkillTier.ROOT, null);
        ShipSkillData healthy = ShipSkillDataManager.get("healthy");
        StartingRoots.choose(healthy, root);
        ShipTrees.allocate(healthy, lobster, 3);
        ItemCostLedger.recordPaidItemCost(healthy, "lobster", lobster.getType().getItemCost());
        ShipTrees.allocate(healthy, node("removed"), 3);
        ShipSkillData rootless = ShipSkillDataManager.get("rootless");
        StartingRoots.choose(rootless, removedRoot);
        ShipTrees.allocate(rootless, lobster, 3);
        ItemCostLedger.recordPaidItemCost(rootless, "lobster", lobster.getType().getItemCost());
        rootless.incrementLevel();
        List<SkillItemCost> refunds = new ArrayList<>();
        Map<String, SkillNode> tree = Map.of("root", root, "lobster", lobster);

        ShipTreeRepairs.forgetUnknownNodes(tree, tree, Map.of(), shipId -> true, refunds::add);

        assertEquals(List.of("root", "lobster"), List.copyOf(healthy.getAllocatedNodeIds()));
        assertTrue(rootless.getAllocatedNodeIds().isEmpty());
        assertEquals(1, rootless.getLevel());
        assertEquals(List.of(new SkillItemCost("lobster", 50f)), refunds);
    }

    @Test
    void nodesDroppedWithASwitchedOffVolumeRefundTheirItemCostAndBankedAllocation() {
        SkillNode root = typedNode("root", SkillTier.ROOT, null);
        SkillNode lobster = typedNode("lobster", SkillTier.SMALL, new SkillItemCost("lobster", 50f));
        SkillNode freebie = typedNode("freebie", SkillTier.SMALL, null);
        ShipSkillData ship = ShipSkillDataManager.get("ship");
        StartingRoots.choose(ship, root);
        ShipTrees.allocate(ship, lobster, 3);
        ItemCostLedger.recordPaidItemCost(ship, "lobster", lobster.getType().getItemCost());
        ship.addFreeAllocation();
        ShipTrees.allocate(ship, freebie, 3);
        List<SkillItemCost> refunds = new ArrayList<>();

        ShipTreeRepairs.forgetUnknownNodes(Map.of("root", root), Map.of("root", root), Map.of(), shipId -> true, refunds::add);

        assertEquals(List.of("root"), List.copyOf(ship.getAllocatedNodeIds()));
        assertEquals(List.of(new SkillItemCost("lobster", 50f)), refunds);
        assertEquals(1, ship.getBankedFreeAllocations());
    }

    @Test
    void shipsThePlayerNoLongerOwnsLoseRemovedNodesWithoutARefund() {
        SkillNode root = typedNode("root", SkillTier.ROOT, null);
        SkillNode lobster = typedNode("lobster", SkillTier.SMALL, new SkillItemCost("lobster", 50f));
        SkillNode removedRoot = typedNode("removed_root", SkillTier.ROOT, null);
        ShipSkillData owned = ShipSkillDataManager.get("owned");
        StartingRoots.choose(owned, root);
        ShipTrees.allocate(owned, lobster, 3);
        ItemCostLedger.recordPaidItemCost(owned, "lobster", lobster.getType().getItemCost());
        ShipSkillData sold = ShipSkillDataManager.get("sold");
        StartingRoots.choose(sold, root);
        ShipTrees.allocate(sold, lobster, 3);
        ItemCostLedger.recordPaidItemCost(sold, "lobster", lobster.getType().getItemCost());
        ShipSkillData destroyed = ShipSkillDataManager.get("destroyed");
        StartingRoots.choose(destroyed, removedRoot);
        ShipTrees.allocate(destroyed, lobster, 3);
        ItemCostLedger.recordPaidItemCost(destroyed, "lobster", lobster.getType().getItemCost());
        List<SkillItemCost> refunds = new ArrayList<>();

        ShipTreeRepairs.forgetUnknownNodes(Map.of("root", root), Map.of("root", root), Map.of(), "owned"::equals, refunds::add);

        assertEquals(List.of("root"), List.copyOf(sold.getAllocatedNodeIds()));
        assertTrue(destroyed.getAllocatedNodeIds().isEmpty());
        assertEquals(List.of(new SkillItemCost("lobster", 50f)), refunds);
    }

    @Test
    void nodesStrandedBehindARemovedNodeAreReleasedAndRefunded() {
        SkillNode root = typedNode("root", SkillTier.ROOT, null);
        SkillNode bridge = TestTrees.unregistered("bridge", typedNode("bridge", SkillTier.SMALL, null).getType(), "root");
        SkillType lobsterType = typedNode("lobster", SkillTier.SMALL, new SkillItemCost("lobster", 50f)).getType();
        SkillNode behind = TestTrees.unregistered("behind", lobsterType, "bridge");
        ShipSkillData ship = ShipSkillDataManager.get("ship");
        StartingRoots.choose(ship, root);
        ShipTrees.allocate(ship, bridge, 3);
        ShipTrees.allocate(ship, behind, 3);
        ItemCostLedger.recordPaidItemCost(ship, "behind", lobsterType.getItemCost());
        List<SkillItemCost> refunds = new ArrayList<>();
        Map<String, SkillNode> tree = Map.of("root", root, "behind", behind);

        ShipTreeRepairs.forgetUnknownNodes(tree, tree, Map.of(), shipId -> true, refunds::add);

        assertEquals(List.of("root"), List.copyOf(ship.getAllocatedNodeIds()));
        assertEquals(List.of(new SkillItemCost("lobster", 50f)), refunds);
    }

    @Test
    void anItemCostNodeThatWasNeverChargedRefundsNothingWhenItIsRemoved() {
        SkillNode root = typedNode("root", SkillTier.ROOT, null);
        SkillNode lobster = typedNode("lobster", SkillTier.SMALL, new SkillItemCost("lobster", 50f));
        ShipSkillData adopted = ShipSkillDataManager.get("adopted");
        StartingRoots.choose(adopted, root);
        ShipTrees.allocate(adopted, lobster, 3);
        List<SkillItemCost> refunds = new ArrayList<>();

        ShipTreeRepairs.forgetUnknownNodes(Map.of("root", root), Map.of("root", root), Map.of(), shipId -> true, refunds::add);

        assertEquals(List.of("root"), List.copyOf(adopted.getAllocatedNodeIds()));
        assertTrue(refunds.isEmpty());
    }
}
