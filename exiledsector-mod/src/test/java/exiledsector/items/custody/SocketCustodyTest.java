package exiledsector.items.custody;

import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.skills.AnchorLinks;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketCustodyTest {

    private final ItemStore store = new ItemStore();
    private final Map<String, ShipSkillData> ships = new LinkedHashMap<>();
    private final Set<String> lost = new HashSet<>();
    private SkillNode socket;

    @BeforeEach
    void setUp() throws Exception {
        socket = TestTrees.node("socket", SkillTier.SOCKET);
        ItemFixtures.registerMilitaryAndSubroutine();
    }

    private Item install(String shipId) {
        Item item = store.add(ItemDefinitions.get(ItemFixtures.SUBROUTINE), shipId.hashCode());
        ShipSkillData data = new ShipSkillData();
        ShipTrees.allocate(data, socket, 3);
        data.socketItem("socket", item.id());
        ships.put(shipId, data);
        return item;
    }

    @Test
    void aShipOutOfCustodyKeepsTheVolumeItsAnchorOpenedEvenThoughTheAnchorReturnsToStorage() {
        SkillNode root = TestTrees.root("root", "Root");
        SkillNode anchorSocket = TestTrees.node("anchor_socket", socket.getType(), "root");
        TestTrees.taggedNode("exit", SkillTier.WORMHOLE_EXIT, "hegemony", "volume_node");
        SkillNode volumeNode = TestTrees.taggedNode("volume_node", SkillTier.SMALL, "hegemony", "exit");
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return "anchor_item".equals(socketedItemId) ? "exit" : null;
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
        ShipSkillData data = new ShipSkillData();
        ShipTrees.chooseStartingRoot(data, root);
        ShipTrees.allocate(data, anchorSocket, 1);
        data.socketItem("anchor_socket", "anchor_item");
        ShipTrees.openAnchorWormholes(data, 10);
        ShipTrees.allocate(data, volumeNode, 1);
        ships.put("ship-a", data);

        SocketCustody.reconcile(ships, Set.of(), lost, store);

        assertTrue(data.getSocketedItems().isEmpty());
        assertTrue(data.isAllocated("exit") && data.isAllocated("volume_node") && data.isAllocated("anchor_socket"));
    }

    @Test
    void aSoldOrScuttledShipReturnsItsItemsToStorage() {
        Item item = install("ship-a");

        SocketCustody.reconcile(ships, Set.of(), lost, store);

        assertNull(ships.get("ship-a").getSocketedItem("socket"));
        assertNotNull(store.find(item.id()));
    }

    @Test
    void aRecoveredShipKeepsItsItemsAndIsNoLongerCountedAsLost() {
        Item item = install("ship-a");
        lost.add("ship-a");

        SocketCustody.reconcile(ships, Set.of("ship-a"), lost, store);

        assertEquals(item.id(), ships.get("ship-a").getSocketedItem("socket"));
        assertTrue(lost.isEmpty());
    }

    @Test
    void onlyTheLostShipsItemsAreDestroyed() {
        Item kept = install("ship-a");
        Item returned = install("ship-b");
        Item destroyed = install("ship-c");
        lost.add("ship-c");

        SocketCustody.reconcile(ships, Set.of("ship-a"), lost, store);

        assertNotNull(store.find(kept.id()));
        assertNotNull(store.find(returned.id()));
        assertNull(store.find(destroyed.id()));
        assertEquals(List.of(kept, returned), store.owned());
    }
}
