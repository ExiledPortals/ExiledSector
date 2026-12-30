package exiledsector.skills;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        exit = node("exit", SkillTier.WORMHOLE_EXIT, VOLUME, "vol_a");
        volumeSmall = node("vol_a", SkillTier.SMALL, VOLUME, "exit");
        volumeNotable = node("vol_b", SkillTier.NOTABLE, VOLUME, "vol_a");
        topology = SkillTreeTopology.of(List.of(root, coreNode, socket, secondSocket, exit, volumeSmall, volumeNotable));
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
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, coreNode, 1);
        ShipTrees.allocate(data, socket, 1);
        return data;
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
}
