package exiledsector.items.custody;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemFixtures;
import exiledsector.items.ItemStore;
import exiledsector.items.NodeSocketable;
import exiledsector.items.TestItemRows;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketFitRepairTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();
    private final ItemStore chartStore = ItemStore.forStarCharts();
    private final Map<String, ShipSkillData> ships = new LinkedHashMap<>();
    private SkillNode firstSocket;
    private SkillNode secondSocket;
    private SkillNode plainNode;

    @BeforeEach
    void setUp() throws Exception {
        SkillType socketKind = new SkillType.Builder("socket_type", "Socket", "", SkillTier.SOCKET).build();
        firstSocket = TestTrees.node("socket_a", socketKind);
        secondSocket = TestTrees.node("socket_b", socketKind);
        plainNode = TestTrees.node("plain", new SkillType.Builder("plain_type", "Plain", "", SkillTier.SMALL).build());
        StarChartFixtures.registerShipped();
        TestItemRows.register(new JSONArray()
                .put(ItemFixtures.subroutineRow("chip"))
                .put(HullItemRows.uniqueRow("gunners", "weapon_mount", "HULL_MULT:4:6")));
    }

    private ShipSkillData shipWith(Item inFirst, Item inSecond) {
        ShipSkillData shipData = new ShipSkillData();
        ShipTrees.allocate(shipData, firstSocket, 3);
        ShipTrees.allocate(shipData, secondSocket, 3);
        shipData.socketItem(firstSocket.getId(), inFirst.id());
        shipData.socketItem(secondSocket.getId(), inSecond.id());
        ships.put("ship", shipData);
        return shipData;
    }

    private Item starChart() {
        return chartStore.add(ItemData.rolled(ItemDefinitions.get(StarChartFixtures.TEST_FIXED), 3L, ItemRoll.atTier(1)));
    }

    @Test
    void aTreeSocketTakesSubroutinesAndHullItemsButNoOtherNode() {
        Item chip = store.add(ItemDefinitions.get("chip"), 1L);
        Item gunners = store.add(ItemDefinitions.get("gunners"), 2L);

        assertTrue(NodeSocketable.fits(chip, firstSocket));
        assertTrue(NodeSocketable.fits(gunners, firstSocket));
        assertFalse(NodeSocketable.fits(gunners, plainNode));
        assertFalse(NodeSocketable.fits(starChart(), firstSocket));
    }

    @Test
    void socketedHullItemsStayInPlace() {
        Item chip = store.add(ItemDefinitions.get("chip"), 1L);
        Item gunners = store.add(ItemDefinitions.get("gunners"), 2L);
        ShipSkillData shipData = shipWith(chip, gunners);

        assertEquals(List.of(), SocketFitRepair.returnMisfits(ships, store));
        assertEquals(gunners.id(), shipData.getSocketedItem(secondSocket.getId()));
    }

    @Test
    void itemsWhoseDefinitionIsMissingAreLeftInPlace() throws Exception {
        Item chip = store.add(ItemDefinitions.get("chip"), 1L);
        Item gunners = store.add(ItemDefinitions.get("gunners"), 2L);
        ShipSkillData shipData = shipWith(chip, gunners);
        ItemDefinitions.register(Map.of());

        assertEquals(List.of(), SocketFitRepair.returnMisfits(ships, store));
        assertEquals(gunners.id(), shipData.getSocketedItem(secondSocket.getId()));
    }

    @Test
    void aMetamorphosedItemThatChangedTypeLeavesItsTreeSocket() {
        Item chip = store.add(ItemDefinitions.get("chip"), 1L);
        Item chart = starChart();
        ShipSkillData shipData = shipWith(chip, chart);

        assertFalse(SocketCustody.unsocketIfMisfit(ships, chip));
        assertTrue(SocketCustody.unsocketIfMisfit(ships, chart));
        assertNull(shipData.getSocketedItem(secondSocket.getId()));
        assertEquals(chip.id(), shipData.getSocketedItem(firstSocket.getId()));
    }
}
