package exiledsector.skills.shiptree;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.layout.TreeTopology;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.allocation.ReleasedNodes;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeTopology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WormholeAnchorLinksTest {

    private static final String ANCHOR = "anchor_1";
    private static final String SECOND_ANCHOR = "anchor_2";
    private static final String VOLUME = "hegemony";

    private final Map<String, String> exitByItemId = new HashMap<>();
    private final Set<String> inertItemIds = new HashSet<>();
    private int lookupRevision;
    private SkillNode root;
    private SkillNode coreNode;
    private SkillNode socket;
    private SkillNode secondSocket;
    private SkillNode stableLocation;
    private SkillNode exit;
    private SkillNode volumeSmall;
    private SkillNode volumeNotable;
    private SkillTreeTopology topology;

    @BeforeEach
    void setUp() {
        root = node("root", SkillTier.ROOT, "core");
        coreNode = node("core_a", SkillTier.SMALL, "core", "root");
        socket = node("socket", SkillTier.SOCKET, "core", "core_a");
        secondSocket = node("socket_b", SkillTier.SOCKET, "core", "core_a");
        stableLocation = node("stable", SkillTier.STABLE_LOCATION, "core", "core_a");
        exit = node("exit", SkillTier.WORMHOLE_EXIT, VOLUME, "vol_a");
        volumeSmall = node("vol_a", SkillTier.SMALL, VOLUME, "exit");
        volumeNotable = node("vol_b", SkillTier.NOTABLE, VOLUME, "vol_a");
        topology = SkillTreeTopology.of(List.of(root, coreNode, socket, secondSocket, stableLocation, exit, volumeSmall, volumeNotable));
        exitByItemId.put(ANCHOR, "exit");
        exitByItemId.put(SECOND_ANCHOR, "exit");
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return exitByItemId.get(socketedItemId);
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return !inertItemIds.contains(socketedItemId);
            }

            @Override
            public int revision() {
                return lookupRevision;
            }
        });
    }

    private static SkillNode node(String id, SkillTier tier, String volume, String... connectedTo) {
        return unregistered(id, type(id + "_type", id, tier).build(), List.of(volume), connectedTo);
    }

    private ShipSkillData shipWithSocket() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, coreNode, 1);
        ShipTrees.allocate(data, socket, 1);
        return data;
    }

    private ShipSkillData shipWithOpenVolume() {
        ShipSkillData data = shipWithSocket();
        data.socketItem("socket", ANCHOR);
        ShipTrees.openAnchorWormholes(data, 100);
        ShipTrees.allocate(data, volumeSmall, 1);
        ShipTrees.allocate(data, volumeNotable, 1);
        return data;
    }

    private AllocationCheck gate(ShipSkillData data, int maxAllocatedNodes) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.of(data,
                ShipFactsFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), null, null);
        return new AllocationCheck(data, topology, "root", new AllocationCheck.Budget(100, 1, maxAllocatedNodes), eligibility);
    }

    @Test
    void aSocketedAnchorLinksItsSocketAndExitOnlyWhileTheSocketIsAllocated() {
        ShipSkillData data = shipWithSocket();
        data.socketItem("socket", ANCHOR);

        assertEquals("exit", ShipTreeLinks.wormholePartner(data, socket));
        assertEquals("socket", ShipTreeLinks.wormholePartner(data, exit));
        assertEquals("exit", ShipTreeLinks.anchorExit(data, "socket"));

        ShipTrees.deallocate(data, socket);

        assertNull(ShipTreeLinks.wormholePartner(data, socket));
        assertNull(ShipTreeLinks.wormholePartner(data, exit));
    }

    @Test
    void openingAllocatesTheExitAtNoCostButNeedsAFreeNodeSlot() {
        ShipSkillData data = shipWithSocket();
        data.socketItem("socket", ANCHOR);
        int paidBefore = ShipTrees.paidNodeCount(data);

        assertEquals(List.of(), ShipTrees.openAnchorWormholes(data, data.getAllocatedNodeIds().size()));
        assertFalse(data.isAllocated("exit"));

        assertEquals(List.of("exit"), ShipTrees.openAnchorWormholes(data, data.getAllocatedNodeIds().size() + 1));
        assertTrue(data.isAllocated("exit"));
        assertTrue(data.isFreeNode("exit"));
        assertEquals(paidBefore, ShipTrees.paidNodeCount(data));
    }

    @Test
    void aSecondAnchorForTheSameExitStaysInert() {
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, secondSocket, 1);
        data.socketItem("socket", ANCHOR);
        data.socketItem("socket_b", SECOND_ANCHOR);

        assertEquals("exit", ShipTreeLinks.anchorExit(data, "socket"));
        assertNull(ShipTreeLinks.anchorExit(data, "socket_b"));
        assertEquals("socket", ShipTreeLinks.anchorSocket(data, "exit"));
    }

    @Test
    void anExitIsNeverAllocatedByAPathFromInsideItsVolume() {
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, volumeSmall, 1);

        assertEquals(AllocationCheck.Refusal.NOT_CONNECTED, gate(data, 100).allocation(exit).refusal());
        assertFalse(TreeReach.reachableAllocatedNodeIds(data, topology, "root", Set.of()).contains("vol_a"));
    }

    @Test
    void theReachabilitySearchOnlyEntersAnExitThroughItsAnchor() {
        ShipSkillData data = shipWithOpenVolume();

        assertTrue(TreeReach.reachableAllocatedNodeIds(data, topology, "root", Set.of()).containsAll(List.of("exit", "vol_a", "vol_b")));

        data.unsocketItem("socket");

        assertFalse(TreeReach.reachableAllocatedNodeIds(data, topology, "root", Set.of()).contains("exit"));
    }

    @Test
    void removingTheAnchorReleasesEveryNodeReachedThroughItAndRefundsThem() {
        ShipSkillData data = shipWithSocket();
        data.socketItem("socket", ANCHOR);
        ShipTrees.openAnchorWormholes(data, 100);
        data.addFreeAllocation();
        ShipTrees.allocate(data, volumeSmall, 1);
        ShipTrees.allocate(data, volumeNotable, 1);
        ItemCostLedger.recordPaidItemCost(data, "vol_b", new SkillItemCost("alpha_core", 1f));
        int paidBefore = ShipTrees.paidNodeCount(data);

        data.unsocketItem("socket");
        ReleasedNodes released = ShipTrees.releaseUnreachable(data, topology, "root");

        assertEquals(Set.of("exit", "vol_a", "vol_b"), Set.copyOf(released.nodeIds()));
        assertEquals(List.of(new SkillItemCost("alpha_core", 1f)), released.charges());
        assertTrue(data.isAllocated("socket") && data.isAllocated("core_a"));
        assertEquals(0, data.getBankedFreeAllocations());
        assertEquals(paidBefore - 2, ShipTrees.paidNodeCount(data));
    }

    @Test
    void deallocatingTheSocketIsAlwaysAllowedAndReleasesTheVolume() {
        ShipSkillData data = shipWithOpenVolume();

        assertTrue(TreeReach.canDeallocate(data, socket, topology, "root"));
        assertTrue(gate(data, 100).deallocation(socket).allowed());

        ShipTrees.deallocate(data, socket);
        ReleasedNodes released = ShipTrees.releaseUnreachable(data, topology, "root");

        assertFalse(data.isAllocated("exit"));
        assertEquals(Set.of("vol_a", "vol_b"), Set.copyOf(released.nodeIds()));
        assertTrue(data.getSocketedItems().isEmpty());
    }

    @Test
    void deallocatingTheExitClosesTheWormholeAndTakesItsSocketWithIt() {
        ShipSkillData data = shipWithOpenVolume();

        assertTrue(TreeReach.canDeallocate(data, exit, topology, "root"));

        ShipTrees.deallocate(data, exit);

        assertFalse(data.isAllocated("socket"));
        assertTrue(data.getSocketedItems().isEmpty());
        assertEquals(Set.of("vol_a", "vol_b"), Set.copyOf(ShipTrees.releaseUnreachable(data, topology, "root").nodeIds()));
    }

    @Test
    void releasingAnAnchorExitKeepsTheAnchorInItsStableLocation() {
        ShipSkillData data = shipWithSocket();
        ShipTrees.allocate(data, stableLocation, 1);
        data.socketItem("stable", ANCHOR);
        ShipTrees.openAnchorWormholes(data, 100);
        ShipTrees.allocate(data, volumeSmall, 1);
        ShipTrees.allocate(data, volumeNotable, 1);
        Set<String> previewed = ShipTrees.previewRelease(data, topology, "root", planned -> ShipTrees.releaseNode(planned, exit));

        ReleasedNodes released = ShipTrees.release(data, topology, "root", List.of(exit));

        assertEquals(Set.of("exit", "vol_a", "vol_b"), previewed);
        assertEquals(previewed, Set.copyOf(released.nodeIds()));
        assertTrue(data.isAllocated("stable"));
        assertEquals(ANCHOR, data.getSocketedItem("stable"));
    }

    @Test
    void anOrdinaryNodeThatWouldStrandTheVolumeIsStillRefused() {
        ShipSkillData data = shipWithOpenVolume();

        assertFalse(TreeReach.canDeallocate(data, coreNode, topology, "root"));
        assertFalse(TreeReach.canDeallocate(data, volumeSmall, topology, "root"));
        assertTrue(TreeReach.canDeallocate(data, volumeNotable, topology, "root"));
    }

    @Test
    void aPreviewNamesWhatClosingWouldReleaseWithoutChangingTheShip() {
        ShipSkillData data = shipWithOpenVolume();

        Set<String> released = ShipTrees.previewRelease(data, topology, "root", planned -> planned.unsocketItem("socket"));

        assertEquals(Set.of("exit", "vol_a", "vol_b"), released);
        assertEquals(2, ShipTrees.opNodesReturnedBy(data, released));
        assertTrue(data.isAllocated("vol_b"));
        assertEquals(ANCHOR, data.getSocketedItem("socket"));
    }

    @Test
    void thePlanningCopySeesTheSameLinksAndFollowsTheLiveSockets() {
        ShipSkillData data = shipWithOpenVolume();
        ShipSkillData plan = ShipTrees.planningCopy(data);

        assertEquals("exit", ShipTreeLinks.wormholePartner(plan, socket));

        data.unsocketItem("socket");
        plan.mirrorSocketedItems(data);

        assertNull(ShipTreeLinks.wormholePartner(plan, socket));
    }

    @Test
    void theShipsWormholePairsListOnlyOpenAnchorWormholes() {
        ShipSkillData data = shipWithSocket();
        data.socketItem("socket", ANCHOR);

        assertTrue(ShipTreeLinks.wormholePairs(data, topology).isEmpty());

        ShipTrees.openAnchorWormholes(data, 100);

        assertEquals(List.of(new TreeTopology.WormholePair<>(socket, exit)), ShipTreeLinks.wormholePairs(data, topology));
    }

    @Test
    void aRespecOfTheSocketRemovesTheVolumeFirstAndTheExitWithTheSocket() {
        ShipSkillData data = shipWithOpenVolume();

        List<String> planIds = RespecPlan.of(data, topology, "root", socket).stream().map(SkillNode::getId).toList();

        assertEquals(List.of("vol_b", "vol_a", "socket"), planIds);
    }

    @Test
    void anExitThatWentDormantWakesThroughItsAnchor() {
        ShipSkillData data = shipWithOpenVolume();
        Map<String, SkillNode> fullTree = new LinkedHashMap<>();
        for (SkillNode node : List.of(root, coreNode, socket, secondSocket, stableLocation, exit, volumeSmall, volumeNotable)) {
            fullTree.put(node.getId(), node);
        }
        Map<String, SkillNode> coreOnly = new LinkedHashMap<>(fullTree);
        coreOnly.keySet().removeAll(List.of("exit", "vol_a", "vol_b"));

        ShipTreeRenames.forgetUnknownNodes(data, coreOnly, fullTree, Map.of());
        assertTrue(data.getDormantNodeIds().containsAll(List.of("exit", "vol_a", "vol_b")));

        DormantNodes.wakeDormantNodes(data, fullTree, 100, dormantNode -> true);

        assertTrue(data.isAllocated("exit") && data.isAllocated("vol_a") && data.isAllocated("vol_b"));
    }

    @Test
    void trimmingATreeNeverClosesAWormholeOnItsOwn() {
        ShipSkillData data = shipWithOpenVolume();
        Map<String, SkillNode> tree = new LinkedHashMap<>();
        for (SkillNode node : List.of(root, coreNode, socket, secondSocket, stableLocation, exit, volumeSmall, volumeNotable)) {
            tree.put(node.getId(), node);
        }

        assertEquals(List.of("vol_b", "vol_a"), ShipTrees.trimPaidNodes(data, tree, topology));
        assertTrue(data.isAllocated("socket") && data.isAllocated("exit"));
    }

    @Test
    void anInertAnchorStaysLinkedButOnlyOpensOnceItCan() {
        ShipSkillData data = shipWithSocket();
        inertItemIds.add(ANCHOR);
        data.socketItem("socket", ANCHOR);

        assertEquals("exit", ShipTreeLinks.anchorExit(data, "socket"));
        assertEquals(List.of(), ShipTrees.openAnchorWormholes(data, 100));

        inertItemIds.clear();

        assertEquals(List.of("exit"), ShipTrees.openAnchorWormholes(data, 100));
    }

    @Test
    void anOpenWormholeWhoseAnchorReadsInertKeepsItsVolumeThroughOtherChanges() {
        ShipSkillData data = shipWithOpenVolume();
        ShipTrees.allocate(data, secondSocket, 1);
        inertItemIds.add(ANCHOR);
        lookupRevision++;

        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(data, topology, "root");
        ShipTrees.deallocate(data, secondSocket);
        ReleasedNodes released = ShipTrees.releaseNewlyStranded(data, topology, "root", reachableBefore);

        assertTrue(released.isEmpty());
        assertEquals("exit", ShipTreeLinks.wormholePartner(data, socket));
        assertTrue(data.isAllocated("exit") && data.isAllocated("vol_a") && data.isAllocated("vol_b"));
        assertEquals(Set.of("vol_b"), ShipTrees.previewRelease(data, topology, "root", planned -> ShipTrees.deallocate(planned, volumeNotable)));
    }

    @Test
    void aVolumeNoLinkReachesIsLeftAloneByUnrelatedChanges() {
        ShipSkillData data = shipWithOpenVolume();
        ShipTrees.allocate(data, secondSocket, 1);
        exitByItemId.clear();
        lookupRevision++;

        Set<String> reachableBefore = TreeReach.reachableAllocatedNodeIds(data, topology, "root");
        ShipTrees.deallocate(data, secondSocket);

        assertTrue(ShipTrees.releaseNewlyStranded(data, topology, "root", reachableBefore).isEmpty());
        assertTrue(data.isAllocated("vol_a") && data.isAllocated("vol_b"));
    }

    @Test
    void aChangeInTheLookupReopensTheLinkCacheWithoutAnAllocationChange() {
        ShipSkillData data = shipWithSocket();
        exitByItemId.remove(ANCHOR);
        data.socketItem("socket", ANCHOR);

        assertNull(ShipTreeLinks.anchorExit(data, "socket"));

        exitByItemId.put(ANCHOR, "exit");
        lookupRevision++;

        assertEquals("exit", ShipTreeLinks.anchorExit(data, "socket"));
    }
}
