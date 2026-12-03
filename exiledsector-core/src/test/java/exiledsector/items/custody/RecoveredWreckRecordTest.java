package exiledsector.items.custody;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.MockSector;
import exiledsector.items.ItemStore;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecoveredWreckRecordTest {

    private MockSector mockSector;

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
    }

    @Test
    void aRecoveredWreckOfALostShipTakesOverThatShipsRecord() {
        ShipSkillData lostShipTree = new ShipSkillData();
        ShipSkillDataManager.put("lost-ship", lostShipTree);
        Set<String> lostInCombat = lostInCombat();
        lostInCombat.add("lost-ship");

        SocketCustody.recordRecovered(List.of(member("wreck", "lost-ship")));

        assertSame(lostShipTree, ShipSkillDataManager.find("wreck"));
        assertNull(ShipSkillDataManager.find("lost-ship"));
        assertFalse(lostInCombat.contains("lost-ship"));
    }

    @Test
    void aRecoveredWreckAlsoTakesOverItsModulesTrees() {
        ShipSkillDataManager.put("lost-ship", new ShipSkillData());
        ShipSkillData moduleTree = new ShipSkillData();
        ShipSkillDataManager.put(ShipRecords.moduleRecordId("lost-ship", "WS0001"), moduleTree);
        ShipSkillData otherShipsModuleTree = new ShipSkillData();
        ShipSkillDataManager.put(ShipRecords.moduleRecordId("other-ship", "WS0001"), otherShipsModuleTree);
        lostInCombat().add("lost-ship");

        SocketCustody.recordRecovered(List.of(member("wreck", "lost-ship")));

        assertSame(moduleTree, ShipSkillDataManager.find(ShipRecords.moduleRecordId("wreck", "WS0001")));
        assertNull(ShipSkillDataManager.find(ShipRecords.moduleRecordId("lost-ship", "WS0001")));
        assertSame(otherShipsModuleTree, ShipSkillDataManager.find(ShipRecords.moduleRecordId("other-ship", "WS0001")));
    }

    @Test
    void aShipLostForGoodTakesItsModulesTreesWithIt() {
        String moduleRecordId = ShipRecords.moduleRecordId("lost-ship", "WS0001");
        Map<String, ShipSkillData> shipDataById = Map.of("lost-ship", new ShipSkillData(), moduleRecordId, new ShipSkillData(),
                "kept-ship", new ShipSkillData());
        Set<String> lostInCombat = new HashSet<>(Set.of("lost-ship"));

        Set<String> lostForGood = SocketCustody.reconcile(shipDataById, Set.of("kept-ship"), lostInCombat, mock(ItemStore.class));

        assertEquals(Set.of("lost-ship", moduleRecordId), lostForGood);
    }

    @Test
    void anOwnedShipsModuleTreesCountAsOwnedByIt() {
        String moduleRecordId = ShipRecords.moduleRecordId("carrier", "WS0001");
        ShipSkillDataManager.put(moduleRecordId, new ShipSkillData());
        ShipSkillDataManager.put(ShipRecords.moduleRecordId("sold-ship", "WS0001"), new ShipSkillData());
        FleetMemberAPI carrier = member("carrier", "carrier");
        Map<String, FleetMemberAPI> owned = new LinkedHashMap<>(Map.of("carrier", carrier));

        SocketCustody.addDockedShips(owned);

        assertEquals(Set.of("carrier", moduleRecordId), owned.keySet());
        assertSame(carrier, owned.get(moduleRecordId));
    }

    @Test
    void aRecoveredCopyOfAShipStillOwnedLeavesThatShipsRecordAlone() {
        ShipSkillData ownedShipTree = new ShipSkillData();
        ShipSkillDataManager.put("owned-ship", ownedShipTree);
        FleetMemberAPI ownedShip = member("owned-ship", "owned-ship");
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(ownedShip));
        when(mockSector.playerFleet().getFleetData()).thenReturn(fleetData);

        SocketCustody.recordRecovered(List.of(member("copy", "owned-ship")));

        assertSame(ownedShipTree, ShipSkillDataManager.find("owned-ship"));
        assertNull(ShipSkillDataManager.find("copy"));
    }

    @Test
    void aShipRecoveredUnderItsOwnIdOrWithItsOwnRecordKeepsIt() {
        ShipSkillData ownTree = new ShipSkillData();
        ShipSkillData formerTree = new ShipSkillData();
        ShipSkillDataManager.put("same-ship", ownTree);
        ShipSkillDataManager.put("treed-ship", ownTree);
        ShipSkillDataManager.put("former-ship", formerTree);

        SocketCustody.recordRecovered(List.of(member("same-ship", "same-ship"), member("treed-ship", "former-ship")));

        assertSame(ownTree, ShipSkillDataManager.find("same-ship"));
        assertSame(ownTree, ShipSkillDataManager.find("treed-ship"));
        assertSame(formerTree, ShipSkillDataManager.find("former-ship"));
    }

    @Test
    void aRecoveredShipWithoutATagMovesNothing() {
        ShipVariantAPI untagged = mock(ShipVariantAPI.class);
        when(untagged.getTags()).thenReturn(List.of());
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getId()).thenReturn("plain");
        when(member.getVariant()).thenReturn(untagged);

        SocketCustody.recordRecovered(List.of(member));

        assertTrue(ShipSkillDataManager.all().isEmpty());
    }

    private Set<String> lostInCombat() {
        Set<String> lostInCombat = new HashSet<>();
        mockSector.persistentData.put(SocketCustody.LOST_KEY, lostInCombat);
        return lostInCombat;
    }

    private static FleetMemberAPI member(String memberId, String taggedShipId) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenReturn(List.of(ShipRecords.SHIP_TAG_PREFIX + taggedShipId));
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getId()).thenReturn(memberId);
        when(member.getVariant()).thenReturn(variant);
        return member;
    }
}
