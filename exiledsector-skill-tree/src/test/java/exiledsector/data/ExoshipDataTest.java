package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.skills.shiptree.AnchorLinks;
import exiledsector.skills.ExoshipNodes;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTreeLinks;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.radius.NodeRadii;
import exiledsector.skills.radius.NodeRadiusCache;
import exiledsector.skills.radius.RadiusSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExoshipDataTest {

    private static final String BEACON_ITEM_ID = "socketable_beacon";
    private static final String RETIRED_BEACON_TYPE_ID = "exotech_beacon";
    private static SkillNode exoship;

    @BeforeAll
    static void loadRealTree() throws Exception {
        NodeRadii.register(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(NodeRadii.DATA_PATH)));
        RealSkillData.load();
        exoship = ExoshipNodes.exoship();
    }

    private static List<SkillNode> nodes() {
        return SkillTree.topology().sortedById();
    }

    @Test
    void theTreeHasOneUngatedExoshipAndItIsTheExoTechExit() {
        List<String> violations = new ArrayList<>();
        List<String> exoships = nodes().stream().filter(ExoshipNodes::isExoship).map(SkillNode::getId).toList();
        if (exoships.size() != 1) {
            violations.add("exoship nodes: " + exoships);
        }
        if (exoship.getType().getTier() != SkillTier.WORMHOLE_EXIT) {
            violations.add(exoship.getId() + " is " + exoship.getType().getTier() + ", not a wormhole exit");
        }
        if (exoship.getPairedNodeId() != null) {
            violations.add(exoship.getId() + " is paired with " + exoship.getPairedNodeId());
        }
        if (!ExoshipNodes.isCarried(exoship)) {
            violations.add(exoship.getId() + " is not carried by itself");
        }
        if (!exoship.getType().getUnlockConditions().isEmpty()) {
            violations.add(exoship.getId() + " is gated, but the beacon anchor carries the RAT unlock: " + exoship.getType().getUnlockConditions());
        }
        if (SkillTree.getType(RETIRED_BEACON_TYPE_ID) != null) {
            violations.add(RETIRED_BEACON_TYPE_ID + " is back as a skill type");
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void noLinkCrossesBetweenTheExoshipAndTheRestOfTheTree() {
        List<String> violations = new ArrayList<>();
        for (SkillNode node : nodes()) {
            for (String connectedId : node.getConnectedNodeIds()) {
                SkillNode connected = SkillTree.get(connectedId);
                if (connected != null && ExoshipNodes.isCarried(node) != ExoshipNodes.isCarried(connected)) {
                    violations.add(node.getId() + " -> " + connectedId);
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void everyNodeTheExoshipCarriesCanBeReachedFromIt() {
        Set<String> reached = new HashSet<>();
        Deque<SkillNode> frontier = new ArrayDeque<>(List.of(exoship));
        while (!frontier.isEmpty()) {
            SkillNode current = frontier.poll();
            if (!reached.add(current.getId())) {
                continue;
            }
            for (String connectedId : current.getConnectedNodeIds()) {
                SkillNode connected = SkillTree.get(connectedId);
                if (connected != null && ExoshipNodes.isCarried(connected)) {
                    frontier.add(connected);
                }
            }
        }

        List<String> violations = nodes().stream().filter(ExoshipNodes::isCarried)
                .map(SkillNode::getId).filter(id -> !reached.contains(id)).map(id -> id + " can't be reached from the Exoship").toList();
        assertEquals(List.of(), violations);
    }

    @Test
    void noNodeTheExoshipCarriesIsACentreOrInsideAnyRadius() {
        NodeRadiusCache cache = SkillTree.radii();
        List<String> excluded = nodes().stream().filter(NodeRadiusCache::isExcluded).map(SkillNode::getId).toList();
        List<String> violations = new ArrayList<>();
        if (excluded.isEmpty()) {
            violations.add("no node is excluded from radii");
        }
        for (RadiusSize size : RadiusSize.values()) {
            for (SkillNode node : nodes()) {
                Set<String> nodeIdsWithin = cache.nodeIdsWithin(node.getId(), size);
                excluded.stream().filter(nodeIdsWithin::contains).forEach(excludedId -> violations.add(excludedId + " inside " + node.getId() + " " + size));
            }
            excluded.stream().filter(excludedId -> !cache.nodeIdsWithin(excludedId, size).isEmpty())
                    .forEach(excludedId -> violations.add(excludedId + " is a " + size + " centre"));
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void socketingTheHyperNavBeaconDocksTheExoshipForFreeAndOpensItsBranches() {
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return BEACON_ITEM_ID.equals(socketedItemId) ? exoship.getId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return true;
            }

            @Override
            public int revision() {
                return 0;
            }
        });
        SkillNode socket = nodes().stream().filter(node -> node.getType().getTier() == SkillTier.SOCKET).findFirst().orElseThrow();
        ShipSkillData shipData = new ShipSkillData();
        ShipTrees.allocate(shipData, socket, 1);

        shipData.socketItem(socket.getId(), BEACON_ITEM_ID);
        ShipTrees.openAnchorWormholes(shipData, Integer.MAX_VALUE);

        List<String> violations = new ArrayList<>();
        if (!shipData.isAllocated(exoship.getId()) || !shipData.isFreeNode(exoship.getId())) {
            violations.add("the beacon doesn't dock " + exoship.getId() + " for free");
        }
        if (!exoship.getId().equals(ShipTreeLinks.wormholePartner(shipData, socket)) || !socket.getId().equals(ShipTreeLinks.wormholePartner(shipData, exoship))) {
            violations.add(socket.getId() + " and " + exoship.getId() + " aren't wormhole partners");
        }
        List<SkillNode> hub = exoship.getConnectedNodeIds().stream().map(SkillTree::get).filter(ExoshipNodes::isCarried).toList();
        if (hub.isEmpty()) {
            violations.add(exoship.getId() + " links to no carried node");
        }
        hub.stream().filter(hubNode -> hubNode.getConnectedNodeIds().stream().noneMatch(id -> shipData.isSatisfied(id, null)))
                .forEach(hubNode -> violations.add(hubNode.getId() + " doesn't open once the Exoship docks"));
        assertEquals(List.of(), violations);
    }
}
