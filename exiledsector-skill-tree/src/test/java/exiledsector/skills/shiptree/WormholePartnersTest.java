package exiledsector.skills.shiptree;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.template.TemplateCapture;
import exiledsector.skills.template.TemplateStep;
import exiledsector.skills.allocation.AllocationCheck;
import exiledsector.skills.allocation.NodeEligibility;
import exiledsector.skills.allocation.RespecPlan;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeTopology;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static exiledsector.skills.TestTrees.wormhole;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WormholePartnersTest {

    private SkillNode root;
    private SkillNode socket;
    private SkillNode exit;
    private SkillNode beyondExit;
    private SkillNode farSide;
    private SkillTreeTopology topology;

    @BeforeEach
    void setUp() {
        root = node("root", SkillTier.ROOT);
        socket = node("socket", SkillTier.SMALL, "root");
        farSide = node("far_side", SkillTier.SMALL);
        exit = node("exit", SkillTier.SMALL, "far_side");
        beyondExit = node("beyond_exit", SkillTier.SMALL, "exit");
        topology = SkillTreeTopology.of(List.of(root, socket, farSide, exit, beyondExit));
    }

    private static SkillNode node(String id, SkillTier tier, String... prerequisiteIds) {
        return unregistered(id, type(id + "_type", id, tier).build(), prerequisiteIds);
    }

    private static SkillNode paired(String id, SkillTier tier, String pairedNodeId) {
        return wormhole(id, type(id + "_type", id, tier).build(), pairedNodeId);
    }

    private ShipSkillData linkedSocketToExit() {
        socket = wormhole("socket", type("socket_type", "socket", SkillTier.WORMHOLE).build(), "exit", "root");
        exit = wormhole("exit", type("exit_type", "exit", SkillTier.WORMHOLE).build(), "socket", "far_side");
        topology = SkillTreeTopology.of(List.of(root, socket, farSide, exit, beyondExit));
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        return data;
    }

    private static AllocationCheck gate(ShipSkillData data, SkillTreeTopology topology, int maxAllocatedNodes) {
        NodeEligibility.Context eligibility = NodeEligibility.Context.of(data,
                ShipFactsFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), null, null);
        return new AllocationCheck(data, topology, "root", new AllocationCheck.Budget(100, 1, maxAllocatedNodes), eligibility);
    }

    @Test
    void theStaticPartnerOfAWormholeIsItsPairedWithId() {
        assertEquals("wormhole_b", WormholePartners.pairedWith(paired("wormhole_a", SkillTier.WORMHOLE, "wormhole_b")));
    }

    @Test
    void aNodeOutsideTheWormholeTierHasNoStaticPartner() {
        assertNull(WormholePartners.pairedWith(paired("stray", SkillTier.SMALL, "wormhole_b")));
        assertNull(WormholePartners.pairedWith(paired("unpaired", SkillTier.WORMHOLE, null)));
    }

    @Test
    void aShipsPartnerIsTheStaticPairing() {
        ShipSkillData data = new ShipSkillData();

        assertEquals("wormhole_b", ShipTreeLinks.wormholePartner(data, paired("wormhole_a", SkillTier.WORMHOLE, "wormhole_b")));
        assertNull(ShipTreeLinks.wormholePartner(data, socket));
    }

    @Test
    void aShipsWormholePairsAreTheTopologysPairs() {
        SkillTreeTopology pairedTopology = SkillTreeTopology.of(List.of(
                paired("wormhole_a", SkillTier.WORMHOLE, "wormhole_b"), paired("wormhole_b", SkillTier.WORMHOLE, "wormhole_a")));

        assertSame(pairedTopology.wormholePairs(), ShipTreeLinks.wormholePairs(new ShipSkillData(), pairedTopology));
    }

    @Test
    void allocatingAnEndGrantsTheShipsPartnerForFreeAndDeallocatingReleasesIt() {
        ShipSkillData data = linkedSocketToExit();

        ShipTrees.allocate(data, socket, 1);

        assertTrue(data.isAllocated("exit"));
        assertTrue(data.isFreeNode("exit"));

        ShipTrees.deallocate(data, socket);

        assertFalse(data.isAllocated("exit"));
    }

    @Test
    void reachabilityCrossesTheShipsPartnerSoRemovingTheEntranceWouldStrandNodesBeyondTheExit() {
        ShipSkillData data = linkedSocketToExit();
        ShipTrees.allocate(data, socket, 1);
        ShipTrees.allocate(data, beyondExit, 1);

        assertTrue(TreeReach.reachableAllocatedNodeIds(data, topology, "root", Set.of()).contains("beyond_exit"));
        assertFalse(TreeReach.canDeallocate(data, socket, topology, "root"));
    }

    @Test
    void theGateNeedsNoSlotForTheShipsPartner() {
        ShipSkillData data = linkedSocketToExit();

        assertEquals(AllocationCheck.Refusal.NODE_CAP, gate(data, topology, 1).allocation(socket).refusal());
        assertTrue(gate(data, topology, 2).allocation(socket).allowed());
    }

    @Test
    void aRespecRemovesWhatLiesBeyondTheShipsPartnerFirst() {
        ShipSkillData data = linkedSocketToExit();
        ShipTrees.allocate(data, socket, 1);
        ShipTrees.allocate(data, beyondExit, 1);

        List<String> planIds = RespecPlan.of(data, topology, "root", socket).stream().map(SkillNode::getId).toList();

        assertEquals(List.of("beyond_exit", "socket"), planIds);
    }

    @Test
    void aCapturedTemplatePlacesTheShipsPartnerRightAfterItsEntrance() {
        Map<String, SkillNode> nodesById = new LinkedHashMap<>();
        for (SkillNode node : List.of(root, socket, farSide, exit, beyondExit)) {
            nodesById.put(node.getId(), node);
        }
        WormholePartners socketToExit = node -> switch (node.getId()) {
            case "socket" -> "exit";
            case "exit" -> "socket";
            default -> null;
        };

        List<TemplateStep> steps = TemplateCapture.capture(List.of("socket", "beyond_exit", "exit"), nodeId -> null, socketToExit, "root",
                nodesById);

        assertEquals(List.of("socket", "exit", "beyond_exit"), steps.stream().map(TemplateStep::nodeId).toList());
    }
}
