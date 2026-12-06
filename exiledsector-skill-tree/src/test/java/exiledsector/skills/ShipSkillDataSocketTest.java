package exiledsector.skills;

import exiledsector.TestSaves;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
        ShipTrees.chooseStartingRoot(data, root);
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
    void installedHullItemsCoverTreeSocketsAndSectionSlots() {
        ShipSkillData data = socketed();
        assertTrue(data.holdsItem("socketable_1"));
        assertFalse(data.holdsItem("socketable_2"));

        data.setStoredHullUpgradePoints(1);
        assertTrue(data.unlockSection("bridge"));
        assertTrue(data.installInSection("bridge", "socketable_2"));

        assertTrue(data.holdsItem("socketable_1"));
        assertTrue(data.holdsItem("socketable_2"));
        assertFalse(new ShipSkillData().holdsItem("socketable_1"));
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
    void aRespecOrResetEmptiesEverySocket() {
        ShipSkillData data = socketed();

        ShipTrees.resetAllocations(data);

        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void anVolumeToggleThatRemovesTheSocketEmptiesIt() {
        ShipSkillData data = socketed();

        ShipTrees.forgetUnknownNodes(data, Map.of("root", root), Map.of("root", root), Map.of());

        assertEquals(Map.of(), data.getSocketedItems());
    }

    @Test
    void aNodeThatStopsBeingASocketLetsGoOfItsItem() {
        ShipSkillData data = socketed();
        SkillNode retyped = unregistered("socket", type("socket_type", SkillTier.SMALL).build(), "root");

        ShipTrees.forgetUnknownNodes(data, Map.of("root", root, "socket", retyped), Map.of("root", root, "socket", retyped), Map.of());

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
