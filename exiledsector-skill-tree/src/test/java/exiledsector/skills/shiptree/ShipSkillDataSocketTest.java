package exiledsector.skills.shiptree;

import exiledsector.TestSaves;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.TestTrees.unregistered;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSkillDataSocketTest {

    private SkillNode root;
    private SkillNode socket;

    @BeforeEach
    void setUp() {
        root = node("root", SkillTier.ROOT);
        socket = node("socket", SkillTier.SOCKET, "root");
    }

    private ShipSkillData socketed() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, socket, 3);
        assertTrue(data.socketItem("socket", "socketable_1"));
        return data;
    }

    @Test
    void anOldSaveHasNoSocketedItems() {
        ShipSkillData data = new ShipSkillData();

        assertEquals(Map.of(), data.getSocketedItems());
        assertNull(data.getSocketedItem("socket"));
        assertNull(data.unsocketItem("socket"));
    }

    @Test
    void aShipHoldsOnlyTheItemsInItsTreeSockets() {
        ShipSkillData data = socketed();

        assertTrue(data.holdsItem("socketable_1"));
        assertFalse(data.holdsItem("socketable_2"));
        assertFalse(new ShipSkillData().holdsItem("socketable_1"));
    }

    @Test
    void clearingRetiredSectionsHandsBackTheirItemsAndKeepsTheTreeSockets() {
        ShipSkillData data = socketed();
        data.unlockedSections = new ArrayList<>(List.of("bridge", "reactor"));
        data.hullItemsBySection = new LinkedHashMap<>(Map.of("bridge", "socketable_2"));
        data.frameworkPoints = 2;
        assertTrue(data.holdsRetiredHullUpgrades());

        assertEquals(List.of("socketable_2"), data.clearRetiredHullUpgrades());

        assertFalse(data.holdsRetiredHullUpgrades());
        assertTrue(data.holdsItem("socketable_1"));
        assertFalse(data.holdsItem("socketable_2"));
    }

    @Test
    void onlyAnAllocatedSocketCanHoldAnItem() {
        ShipSkillData data = new ShipSkillData();

        assertFalse(data.socketItem("socket", "socketable_1"));
        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void swappingReplacesTheItemAndEmptyingReturnsIt() {
        ShipSkillData data = socketed();

        data.socketItem("socket", "socketable_2");
        assertEquals(Map.of("socket", "socketable_2"), data.getSocketedItems());
        assertEquals("socketable_2", data.unsocketItem("socket"));
        assertTrue(data.isAllocated("socket"));
        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void deallocatingTheSocketEmptiesIt() {
        ShipSkillData data = socketed();

        ShipTrees.deallocate(data, socket);

        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void deallocatingTheSocketLeavesItsItemAsAGhostUntilItIsAllocatedAgain() {
        ShipSkillData data = socketed();

        ShipTrees.deallocate(data, socket);
        assertEquals("socketable_1", data.getGhostedItem("socket"));
        assertFalse(data.holdsItem("socketable_1"));

        ShipTrees.allocate(data, socket, 3);
        assertNull(data.getGhostedItem("socket"));
    }

    @Test
    void aGhostIsForgottenOnceItsItemIsSocketedAnywhereOrCleared() {
        ShipSkillData data = socketed();
        ShipTrees.deallocate(data, socket);
        SkillNode secondSocket = node("socket_2", SkillTier.SOCKET, "root");
        ShipTrees.allocate(data, secondSocket, 3);

        data.socketItem("socket_2", "socketable_1");
        assertNull(data.getGhostedItem("socket"));

        ShipTrees.deallocate(data, secondSocket);
        assertEquals("socketable_1", data.clearGhostedItem("socket_2"));
        assertNull(data.getGhostedItem("socket_2"));
    }

    @Test
    void aStableLocationLeavesNoGhostAnchor() {
        SkillNode stableLocation = node("stable_location", SkillTier.STABLE_LOCATION, "root");
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, stableLocation, 3);
        data.socketItem("stable_location", "anchor_1");

        ShipTrees.deallocate(data, stableLocation);

        assertNull(data.getGhostedItem("stable_location"));
    }

    @Test
    void ghostsSurviveASaveAndLoad() {
        ShipSkillData data = socketed();
        ShipTrees.deallocate(data, socket);

        ShipSkillData loaded = TestSaves.roundTrip(TestSaves.plain(), data);

        assertEquals("socketable_1", loaded.getGhostedItem("socket"));
    }

    @Test
    void aRespecOrResetEmptiesEverySocket() {
        ShipSkillData data = socketed();

        ShipTrees.resetAllocations(data);

        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void anVolumeToggleThatRemovesTheSocketEmptiesIt() {
        ShipSkillData data = socketed();

        ShipTreeRenames.forgetUnknownNodes(data, Map.of("root", root), Map.of("root", root), Map.of());

        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void aNodeThatStopsBeingASocketLetsGoOfItsItem() {
        ShipSkillData data = socketed();
        SkillNode retyped = unregistered("socket", type("socket_type", SkillTier.SMALL).build(), "root");

        ShipTreeRenames.forgetUnknownNodes(data, Map.of("root", root, "socket", retyped), Map.of("root", root, "socket", retyped), Map.of());

        assertTrue(data.isAllocated("socket"));
        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void socketedItemsSurviveASaveAndLoad() {
        ShipSkillData data = socketed();

        ShipSkillData loaded = TestSaves.roundTrip(TestSaves.plain(), data);

        assertEquals(Map.of("socket", "socketable_1"), loaded.getSocketedItems());
    }
}
