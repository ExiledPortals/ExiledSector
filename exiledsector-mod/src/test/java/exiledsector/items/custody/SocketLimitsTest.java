package exiledsector.items.custody;

import exiledsector.items.HullItemRows;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemStore;
import exiledsector.items.TestItemRows;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static exiledsector.items.ItemFixtures.doctrineArchiveRow;
import static exiledsector.items.ItemFixtures.subroutineRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketLimitsTest {

    private static final String VOLUME = "volume_sub";
    private static final String BYPASS = "bypass_sub";
    private static final String DOCTRINE = "doctrine_sub";
    private static final String UNIQUE = "unique_sub";
    private static final String LIMITED_UNIQUE = "limited_unique_sub";
    private static final String HULL_ITEM = "plate";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ShipSkillData shipData = new ShipSkillData();

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(subroutineRow(VOLUME, SubroutineKind.MODSPEC_CACHE))
                .put(subroutineRow(BYPASS, SubroutineKind.BYPASS))
                .put(doctrineArchiveRow(DOCTRINE))
                .put(subroutineRow(UNIQUE, SubroutineKind.UNIQUE).put("unique", "true"))
                .put(subroutineRow(LIMITED_UNIQUE, SubroutineKind.UNIQUE).put("unique", "true").put(SubroutineDefinitions.SOCKET_LIMIT_COLUMN, "1"))
                .put(HullItemRows.row(HULL_ITEM, "armor_plating", "HULL_MULT:4:6")));
        SkillType socketType = new SkillType.Builder("socket_type", "Socket", "", SkillTier.SOCKET).build();
        for (String socketId : List.of("socket_1", "socket_2", "socket_3")) {
            ShipTrees.allocate(shipData, TestTrees.node(socketId, socketType), 1);
        }
    }

    private static Item owned(String definitionId, long seed) {
        return ItemStore.get().add(ItemDefinitions.get(definitionId), seed);
    }

    static Stream<Arguments> limitedSubroutines() {
        return Stream.of(
                Arguments.of(DOCTRINE, "a doctrine archive"),
                Arguments.of(BYPASS, "the most subroutines of its kind (1)"),
                Arguments.of(LIMITED_UNIQUE, "the most copies of it (1)"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("limitedSubroutines")
    void aCopyPastTheLimitIsRefusedWithAReasonThePlayerCanReadButSwapsAndMovesAreFine(String definitionId, String reason) {
        Item first = owned(definitionId, 1L);
        Item second = owned(definitionId, 2L);
        assertTrue(SocketLimits.refusal(first, "socket_1", shipData.getSocketedItems()).allowed());
        shipData.socketItem("socket_1", first.id());

        String refusal = SocketLimits.refusal(second, "socket_2", shipData.getSocketedItems()).text(second.name());

        assertEquals(second.name() + " can't be installed: this ship already has " + reason + ".", refusal);
        assertTrue(SocketLimits.refusal(second, "socket_1", shipData.getSocketedItems()).allowed(), "replacing the one already socketed is fine");
        assertTrue(SocketLimits.refusal(first, "socket_2", shipData.getSocketedItems()).allowed(), "moving the same item is not a second copy");
    }

    @Test
    void volumeAndUniqueSubroutinesHaveNoPerShipLimit() {
        for (String definitionId : List.of(VOLUME, UNIQUE)) {
            ShipSkillData ship = new ShipSkillData();
            SkillTree.getAllNodes().values().forEach(socket -> ShipTrees.allocate(ship, socket, 1));
            ship.socketItem("socket_1", owned(definitionId, 1L).id());
            ship.socketItem("socket_2", owned(definitionId, 2L).id());

            assertFalse(SocketLimits.limitReached(owned(definitionId, 3L), "socket_3", ship.getSocketedItems()), definitionId);
        }
    }

    @Test
    void otherKindsAndNpcItemsCountOnlyTowardsTheirOwnKind() {
        shipData.socketItem("socket_1", owned(DOCTRINE, 1L).id());
        shipData.socketItem("socket_2", NpcItems.id(BYPASS, 5L));

        assertFalse(SocketLimits.limitReached(owned(VOLUME, 2L), "socket_3", shipData.getSocketedItems()));
        assertTrue(SocketLimits.limitReached(owned(BYPASS, 3L), "socket_3", shipData.getSocketedItems()));
        assertTrue(SocketLimits.limitReached(owned(DOCTRINE, 9L), "socket_3", shipData.getSocketedItems()));
        assertFalse(SocketLimits.limitReached(owned(HULL_ITEM, 9L), "socket_3", shipData.getSocketedItems()));
    }

    @Test
    void theLimitCountsDefinitionsThroughTheGivenLookup() {
        Map<String, String> socketedItemIds = new LinkedHashMap<>();
        socketedItemIds.put("socket_1", "item_a");
        socketedItemIds.put("socket_2", "missing");
        Map<String, Item> itemsById = Map.of("item_a", owned(BYPASS, 1L));

        assertNotNull(SocketLimits.reachedLimit(owned(BYPASS, 2L), "socket_3", socketedItemIds, itemsById::get));
        assertNull(SocketLimits.reachedLimit(owned(DOCTRINE, 3L), "socket_3", socketedItemIds, itemsById::get));
        assertNull(SocketLimits.reachedLimit(null, "socket_3", socketedItemIds, itemsById::get));
    }

    @Test
    void anUnresolvedSocketedItemDoesNotCountSoTheLoadSweepMustCatchTheExtra() {
        Map<String, String> socketedItemIds = Map.of("socket_1", "unresolved_doctrine");

        assertNull(SocketLimits.reachedLimit(owned(DOCTRINE, 2L), "socket_2", socketedItemIds, itemId -> null));
    }

    @Test
    void theLoadSweepKeepsTheFirstOfAKindBySocketIdAndReturnsTheRestToStorage() {
        Item thirdDoctrine = owned(DOCTRINE, 3L);
        Item firstDoctrine = owned(DOCTRINE, 1L);
        Item secondDoctrine = owned(DOCTRINE, 2L);
        Item firstVolume = owned(VOLUME, 4L);
        ShipSkillData otherShip = new ShipSkillData();
        SkillTree.getAllNodes().values().forEach(socket -> ShipTrees.allocate(otherShip, socket, 1));
        Item otherShipBypass = owned(BYPASS, 5L);
        shipData.socketItem("socket_3", thirdDoctrine.id());
        shipData.socketItem("socket_1", firstDoctrine.id());
        shipData.socketItem("socket_2", secondDoctrine.id());
        otherShip.socketItem("socket_1", otherShipBypass.id());
        otherShip.socketItem("socket_2", firstVolume.id());
        Map<String, ShipSkillData> ships = new LinkedHashMap<>();
        ships.put("ship", shipData);
        ships.put("other", otherShip);

        List<Item> returned = SocketLimits.unsocketExtras(ships, ItemStore.get());

        assertEquals(List.of(secondDoctrine, thirdDoctrine), returned);
        assertEquals(Map.of("socket_1", firstDoctrine.id()), shipData.getSocketedItems());
        assertEquals(Map.of("socket_1", otherShipBypass.id(), "socket_2", firstVolume.id()), otherShip.getSocketedItems());
        assertTrue(ItemStore.get().owned().containsAll(List.of(firstDoctrine, secondDoctrine, thirdDoctrine)), "extras go back to storage");
        assertEquals(List.of(), SocketLimits.unsocketExtras(ships, ItemStore.get()), "a second sweep finds nothing");
    }

    @Test
    void theLoadSweepRunsWithTheSocketFitRepairOnGameLoad() {
        shipData.socketItem("socket_1", owned(BYPASS, 1L).id());
        shipData.socketItem("socket_2", owned(BYPASS, 2L).id());
        ShipSkillDataManager.put("ship", shipData);

        SocketFitRepair.run();

        assertEquals(1, shipData.getSocketedItems().size());
    }

    @Test
    void aDefinitionLimitCountsOnlyCopiesOfThatDefinition() {
        shipData.socketItem("socket_1", owned(LIMITED_UNIQUE, 1L).id());

        assertEquals(1, ItemDefinitions.get(LIMITED_UNIQUE).socketLimit());
        assertTrue(SocketLimits.refusal(owned(UNIQUE, 3L), "socket_2", shipData.getSocketedItems()).allowed(), "another definition does not count");
        assertTrue(SocketLimits.limitReached(owned(LIMITED_UNIQUE, 9L), "socket_2", shipData.getSocketedItems()));
    }

    @Test
    void npcCopiesCountTowardsTheDefinitionLimitSoFleetsRollAtMostTheLimit() {
        shipData.socketItem("socket_1", NpcItems.id(LIMITED_UNIQUE, 5L));

        assertTrue(SocketLimits.limitReached(owned(LIMITED_UNIQUE, 9L), "socket_2", shipData.getSocketedItems()));
        assertFalse(SocketLimits.limitReached(owned(LIMITED_UNIQUE, 9L), "socket_1", shipData.getSocketedItems()));
        assertNull(SocketLimits.reachedLimit(owned(UNIQUE, 4L), "socket_2", shipData.getSocketedItems(), ItemStore::lookup));
    }

    @Test
    void theLoadSweepKeepsTheFirstCopyBySocketIdAndReturnsTheRest() {
        Item thirdCopy = owned(LIMITED_UNIQUE, 3L);
        Item firstCopy = owned(LIMITED_UNIQUE, 1L);
        Item unlimited = owned(UNIQUE, 2L);
        shipData.socketItem("socket_3", thirdCopy.id());
        shipData.socketItem("socket_1", firstCopy.id());
        shipData.socketItem("socket_2", unlimited.id());

        List<Item> returned = SocketLimits.unsocketExtras(Map.of("ship", shipData), ItemStore.get());

        assertEquals(List.of(thirdCopy), returned);
        assertEquals(Map.of("socket_1", firstCopy.id(), "socket_2", unlimited.id()), shipData.getSocketedItems());
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {LIMITED_UNIQUE, BYPASS})
    void aTranspositionThatBreaksTheLimitUnsocketsTheNewcomer(String limitedDefinitionId) {
        Item firstCopy = owned(limitedDefinitionId, 1L);
        Item unique = owned(UNIQUE, 2L);
        shipData.socketItem("socket_1", firstCopy.id());
        shipData.socketItem("socket_2", unique.id());
        Map<String, ShipSkillData> ships = Map.of("ship", shipData);
        assertFalse(SocketCustody.unsocketIfMisfit(ships, unique));

        Item metamorphosed = Item.create(unique.id(), limitedDefinitionId, 9L, List.of());
        ItemStore.get().replace(unique, metamorphosed);

        assertTrue(SocketCustody.unsocketIfMisfit(ships, metamorphosed));
        assertEquals(Map.of("socket_1", firstCopy.id()), shipData.getSocketedItems());
    }
}
