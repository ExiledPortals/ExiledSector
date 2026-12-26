package exiledsector.items.custody;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.Item;
import exiledsector.items.HullItemRows;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.shiptree.NodeGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class TreeSocketCustodyTest {

    private static final String CACHE = "test_cache";
    private static final String BYPASS = "test_bypass";
    private static final String PLATING = "test_plating";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final Map<String, List<String>> grantedNodesByItemId = new HashMap<>();
    private SkillNode root;
    private SkillNode firstSocket;
    private SkillNode secondSocket;
    private SkillNode grantedNotable;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(subroutineRow(CACHE, SubroutineKind.MODSPEC_CACHE))
                .put(subroutineRow(BYPASS, SubroutineKind.BYPASS))
                .put(HullItemRows.row(PLATING, "armor_plating", "HULL_MULT:4:6")));
        root = TestTrees.node("root_1", SkillTier.ROOT, "socket_1", "socket_2");
        firstSocket = TestTrees.node("socket_1", SkillTier.SOCKET, "root_1");
        secondSocket = TestTrees.node("socket_2", SkillTier.SOCKET, "root_1");
        grantedNotable = TestTrees.node("granted_notable_1", SkillTier.NOTABLE);
        NodeGrants.install(new NodeGrants.GrantLookup() {
            @Override
            public List<String> grantedNodeIds(String socketedItemId) {
                return grantedNodesByItemId.getOrDefault(socketedItemId, List.of());
            }

            @Override
            public int revision() {
                return grantedNodesByItemId.hashCode();
            }
        });
    }

    private ShipSkillData rootedShip(ShipSkillData shipData) {
        StartingRoots.choose(shipData, root);
        ShipTrees.allocate(shipData, firstSocket, 1);
        ShipTrees.allocate(shipData, secondSocket, 1);
        return shipData;
    }

    private static JSONObject subroutineRow(String id, SubroutineKind kind) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, kind.id());
    }

    private static Item owned(String definitionId, long seed) {
        return ItemStore.get().add(ItemDefinitions.get(definitionId), seed);
    }

    private void grantFrom(ShipSkillData shipData, Item item) {
        grantedNodesByItemId.put(item.id(), List.of(grantedNotable.getId()));
        ShipTrees.allocateGranted(shipData, grantedNotable);
    }

    @Test
    void anItemUnsocketedForGoingPastItsLimitTakesTheNodeItGrantedWithIt() {
        Item kept = owned(BYPASS, 1L);
        Item extra = owned(BYPASS, 2L);
        ShipSkillData shipData = rootedShip(new ShipSkillData());
        shipData.socketItem(firstSocket.getId(), kept.id());
        shipData.socketItem(secondSocket.getId(), extra.id());
        grantFrom(shipData, extra);

        assertTrue(TreeSocketCustody.INSTANCE.unsocketIfMisfit(shipData, extra));

        assertNull(shipData.getSocketedItem(secondSocket.getId()));
        assertFalse(shipData.isAllocated(grantedNotable.getId()));
        assertTrue(shipData.isAllocated(secondSocket.getId()));
    }

    @Test
    void aHullItemFoundInAStableLocationOnLoadReturnsToStorageAndTakesTheNodeItGrantedWithIt() {
        SkillNode stableLocation = TestTrees.node("stable_1", SkillTier.STABLE_LOCATION, "root_1");
        Item plating = owned(PLATING, 1L);
        ShipSkillData shipData = rootedShip(new ShipSkillData());
        ShipTrees.allocate(shipData, stableLocation, 1);
        shipData.socketItem(stableLocation.getId(), plating.id());
        grantFrom(shipData, plating);

        assertEquals(List.of(plating), TreeSocketCustody.INSTANCE.returnMisfits(shipData, ItemStore.get()));

        assertNull(shipData.getSocketedItem(stableLocation.getId()));
        assertFalse(shipData.isAllocated(grantedNotable.getId()));
    }

    @Test
    void anExtraItemReturnedByTheLoadSweepTakesTheNodeItGrantedWithIt() {
        Item kept = owned(BYPASS, 1L);
        Item extra = owned(BYPASS, 2L);
        ShipSkillData shipData = rootedShip(new ShipSkillData());
        shipData.socketItem(firstSocket.getId(), kept.id());
        shipData.socketItem(secondSocket.getId(), extra.id());
        grantFrom(shipData, extra);

        assertEquals(List.of(extra), SocketLimits.unsocketExtras(Map.of("ship-1", shipData), ItemStore.get()));

        assertNull(shipData.getSocketedItem(secondSocket.getId()));
        assertFalse(shipData.isAllocated(grantedNotable.getId()));
    }

    @Test
    void aCraftThatAddsANodeToAnInstalledItemGrantsItRightAway() {
        game.settings();
        FleetMemberAPI member = TestMember.member("ship-1").hullSize(HullSize.CRUISER).build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(member));
        Item cache = owned(CACHE, 1L);
        ShipSkillData shipData = rootedShip(ShipSkillDataManager.get(member.getId()));
        shipData.socketItem(firstSocket.getId(), cache.id());
        grantedNodesByItemId.put(cache.id(), List.of(grantedNotable.getId()));

        SocketCustody.itemChanged(cache);

        assertTrue(shipData.isAllocated(grantedNotable.getId()));
        assertTrue(shipData.isGrantFree(grantedNotable.getId()));
    }
}
