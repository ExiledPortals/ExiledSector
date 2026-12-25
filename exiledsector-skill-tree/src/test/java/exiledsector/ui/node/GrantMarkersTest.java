package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.subroutine.NodeGrantStatus;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.shiptree.NodeGrants;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrantMarkersTest {

    private static final String CACHE = "cache";
    private static final String SECOND_CACHE = "second_cache";
    private static final String DOUBLE_CACHE = "double_cache";
    private static final Color CACHE_COLOR = new Color(200, 40, 40);
    private static final Color SECOND_CACHE_COLOR = new Color(40, 40, 200);
    private static final Color DOUBLE_CACHE_COLOR = new Color(40, 200, 40);

    private final Map<String, List<String>> grantedNodesByItemId = new HashMap<>();
    private final Map<String, Color> frameColorByItemId = Map.of(CACHE, CACHE_COLOR, SECOND_CACHE, SECOND_CACHE_COLOR,
            DOUBLE_CACHE, DOUBLE_CACHE_COLOR);
    private SkillNode root;
    private SkillNode coreNode;
    private SkillNode socket;
    private SkillNode secondSocket;
    private SkillNode pathNode;
    private SkillNode notable;
    private SkillNode farNotable;
    private SkillTreeTopology topology;
    private GrantMarkers grantMarkers;

    @BeforeEach
    void setUp() {
        root = node("root", SkillTier.ROOT, "core_a");
        coreNode = node("core_a", SkillTier.SMALL, "root", "socket", "socket_b", "core_b");
        socket = node("socket", SkillTier.SOCKET, "core_a");
        secondSocket = node("socket_b", SkillTier.SOCKET, "core_a");
        pathNode = node("core_b", SkillTier.SMALL, "core_a", "notable");
        notable = node("notable", SkillTier.NOTABLE, "core_b", "beyond");
        SkillNode beyond = node("beyond", SkillTier.SMALL, "notable", "far_notable");
        farNotable = node("far_notable", SkillTier.NOTABLE, "beyond");
        topology = SkillTreeTopology.of(List.of(root, coreNode, socket, secondSocket, pathNode, notable, beyond, farNotable));
        grantedNodesByItemId.put(CACHE, List.of("notable"));
        grantedNodesByItemId.put(SECOND_CACHE, List.of("far_notable"));
        grantedNodesByItemId.put(DOUBLE_CACHE, List.of("notable", "far_notable"));
        NodeGrants.install(new NodeGrants.GrantLookup() {
            @Override
            public List<String> grantedNodeIds(String socketedItemId) {
                return grantedNodesByItemId.getOrDefault(socketedItemId, List.of());
            }

            @Override
            public int revision() {
                return 0;
            }
        });
        grantMarkers = new GrantMarkers(frameColorByItemId::get);
    }

    private static SkillNode node(String id, SkillTier tier, String... connectedTo) {
        return TestTrees.taggedNode(id, tier, "core", connectedTo);
    }

    private ShipSkillData shipWithSockets() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, coreNode, 1);
        ShipTrees.allocate(data, socket, 1);
        ShipTrees.allocate(data, secondSocket, 1);
        return data;
    }

    private NodeAllocator.Snapshot snapshotOf(ShipSkillData data) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.of(data,
                ShipFactsFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), null, null);
        AllocationCheck gate = new AllocationCheck(data, topology, "root", new AllocationCheck.Budget(100, 1, 100), eligibility);
        return new NodeAllocator.Snapshot(data, null, 0, Set.of(), Set.of(), gate, null);
    }

    @Test
    void theMapHoldsEveryActiveGrantInItsOwnItemsFrameColour() {
        ShipSkillData data = shipWithSockets();
        data.socketItem("socket", CACHE);
        data.socketItem("socket_b", SECOND_CACHE);
        ShipTrees.allocateGranted(data, notable);
        ShipTrees.allocateGranted(data, farNotable);

        grantMarkers.refresh(snapshotOf(data));

        assertEquals(CACHE_COLOR, grantMarkers.colorFor("notable"));
        assertEquals(SECOND_CACHE_COLOR, grantMarkers.colorFor("far_notable"));
        assertEquals(List.of("socket", "socket_b"), grantMarkers.grantingSocketIds());
        assertEquals(List.of("notable"), grantMarkers.grantedBy("socket"));
        assertEquals(List.of("far_notable"), grantMarkers.grantedBy("socket_b"));
        assertEquals(CACHE_COLOR, grantMarkers.colorForSocket("socket"));
        assertEquals(SECOND_CACHE_COLOR, grantMarkers.colorForSocket("socket_b"));
    }

    @Test
    void aGrantNotYetAllocatedGetsNoMarker() {
        ShipSkillData data = shipWithSockets();
        data.socketItem("socket", CACHE);
        NodeAllocator.Snapshot allocation = snapshotOf(data);

        grantMarkers.refresh(allocation);

        assertEquals(NodeGrantStatus.State.READY, allocation.nodeGrantStatus("socket", "notable").state());
        assertTrue(grantMarkers.isEmpty());
        assertNull(grantMarkers.colorFor("notable"));
        assertEquals(List.of(), grantMarkers.grantingSocketIds());
    }

    @Test
    void aNodeAlsoReachedByPathGetsNoMarker() {
        ShipSkillData data = shipWithSockets();
        ShipTrees.allocate(data, pathNode, 1);
        ShipTrees.allocate(data, notable, 1);
        data.socketItem("socket", DOUBLE_CACHE);
        ShipTrees.allocateGranted(data, farNotable);
        NodeAllocator.Snapshot allocation = snapshotOf(data);

        grantMarkers.refresh(allocation);

        assertEquals(NodeGrantStatus.State.BY_PATH, allocation.nodeGrantStatus("socket", "notable").state());
        assertNull(grantMarkers.colorFor("notable"));
        assertEquals(DOUBLE_CACHE_COLOR, grantMarkers.colorFor("far_notable"));
        assertEquals(List.of("far_notable"), grantMarkers.grantedBy("socket"));
    }

    @Test
    void aSecondSocketGrantingTheSameNodeLeavesTheMarkerWithTheFirst() {
        ShipSkillData data = shipWithSockets();
        data.socketItem("socket", CACHE);
        data.socketItem("socket_b", DOUBLE_CACHE);
        ShipTrees.allocateGranted(data, notable);
        ShipTrees.allocateGranted(data, farNotable);

        grantMarkers.refresh(snapshotOf(data));

        assertEquals(CACHE_COLOR, grantMarkers.colorFor("notable"));
        assertEquals(DOUBLE_CACHE_COLOR, grantMarkers.colorFor("far_notable"));
        assertEquals(List.of("notable"), grantMarkers.grantedBy("socket"));
        assertEquals(List.of("far_notable"), grantMarkers.grantedBy("socket_b"));
    }

    @Test
    void theMapIsReusedUntilTheTreeChangesAndRebuiltAfterASocketChange() {
        ShipSkillData data = shipWithSockets();
        data.socketItem("socket", CACHE);
        ShipTrees.allocateGranted(data, notable);
        grantMarkers.refresh(snapshotOf(data));
        List<String> firstFrame = grantMarkers.grantingSocketIds();

        grantMarkers.refresh(snapshotOf(data));
        assertSame(firstFrame, grantMarkers.grantingSocketIds());

        data.unsocketItem("socket");
        data.socketItem("socket", SECOND_CACHE);
        ShipTrees.releaseUngrantedFreeNodes(data, topology, "root");
        ShipTrees.allocateGranted(data, farNotable);
        grantMarkers.refresh(snapshotOf(data));

        assertNotSame(firstFrame, grantMarkers.grantingSocketIds());
        assertNull(grantMarkers.colorFor("notable"));
        assertEquals(SECOND_CACHE_COLOR, grantMarkers.colorFor("far_notable"));
        assertEquals(List.of("far_notable"), grantMarkers.grantedBy("socket"));
        assertEquals(SECOND_CACHE_COLOR, grantMarkers.colorForSocket("socket"));
    }

    @Test
    void anotherShipsDataRebuildsTheMap() {
        ShipSkillData granted = shipWithSockets();
        granted.socketItem("socket", CACHE);
        ShipTrees.allocateGranted(granted, notable);
        ShipSkillData plain = shipWithSockets();
        grantMarkers.refresh(snapshotOf(granted));

        grantMarkers.refresh(snapshotOf(plain));

        assertTrue(grantMarkers.isEmpty());
    }
}
