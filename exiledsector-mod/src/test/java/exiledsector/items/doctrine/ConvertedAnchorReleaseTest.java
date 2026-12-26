package exiledsector.items.doctrine;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemFixtures;
import exiledsector.skills.shiptree.NodeGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConvertedAnchorReleaseTest {

    private final Map<String, Item> itemsById = new HashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        RealSkillData.load();
        ItemFixtures.registerShippedItems();
        DoctrineArchives.register(HullItemRows.shippedRows(DoctrineArchives.DATA_PATH));
    }

    private String add(String itemId, String definitionId) {
        itemsById.put(itemId, Item.create(itemId, definitionId, 31L, List.of()));
        return itemId;
    }

    private static ShipSkillData withSockets(List<SkillNode> sockets) {
        ShipSkillData data = new ShipSkillData();
        for (SkillNode socket : sockets) {
            ShipTrees.allocate(data, socket, 0);
        }
        return data;
    }

    @Test
    void onlyInfestedArchivesAreUnsocketedAndEveryOtherItemStaysPut() {
        try (TestGame game = TestGame.openInCampaign()) {
            List<SkillNode> sockets = SkillTree.getAllNodes().values().stream().filter(node -> node.getType().getTier() == SkillTier.SOCKET)
                    .sorted(Comparator.comparing(SkillNode::getId)).limit(2).toList();
            String firstSocket = sockets.get(0).getId();
            String secondSocket = sockets.get(1).getId();
            ShipSkillData first = withSockets(sockets);
            first.socketItem(firstSocket, add("threat_archive", "doctrine_archive_threat"));
            first.socketItem(secondSocket, add("luddic_archive", "doctrine_archive_luddic"));
            ShipSkillData second = withSockets(sockets);
            second.socketItem(firstSocket, add("shroud_archive", "doctrine_archive_shrouded"));
            second.socketItem(secondSocket, "missing_item");

            List<String> released = ConvertedAnchorRelease.release(Map.of("first", first, "second", second), itemsById::get);

            assertEquals(List.of("shroud_archive", "threat_archive"), released.stream().sorted().toList());
            assertNull(first.getSocketedItem(firstSocket));
            assertEquals("luddic_archive", first.getSocketedItem(secondSocket));
            assertNull(second.getSocketedItem(firstSocket));
            assertEquals("missing_item", second.getSocketedItem(secondSocket));
        }
    }

    @Test
    void anInfestedArchiveTakesTheNodeItsSocketGrantedWithIt() {
        try (TestGame game = TestGame.openInCampaign()) {
            SkillNode root = TestTrees.node("test_root", SkillTier.ROOT, "test_socket");
            SkillNode socket = TestTrees.node("test_socket", SkillTier.SOCKET, "test_root");
            SkillNode granted = TestTrees.node("test_granted", SkillTier.NOTABLE);
            String archiveId = add("threat_archive", "doctrine_archive_threat");
            NodeGrants.install(new NodeGrants.GrantLookup() {
                @Override
                public List<String> grantedNodeIds(String socketedItemId) {
                    return archiveId.equals(socketedItemId) ? List.of(granted.getId()) : List.of();
                }

                @Override
                public int revision() {
                    return 0;
                }
            });
            ShipSkillData data = new ShipSkillData();
            StartingRoots.choose(data, root);
            ShipTrees.allocate(data, socket, 1);
            data.socketItem(socket.getId(), archiveId);
            ShipTrees.allocateGranted(data, granted);

            assertEquals(List.of(archiveId), ConvertedAnchorRelease.release(Map.of("ship", data), itemsById::get));

            assertNull(data.getSocketedItem(socket.getId()));
            assertFalse(data.isAllocated(granted.getId()));
            assertTrue(data.isAllocated(socket.getId()));
        }
    }
}
