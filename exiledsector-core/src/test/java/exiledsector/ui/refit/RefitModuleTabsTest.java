package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class RefitModuleTabsTest {

    @Test
    void aMemberSharingTheFleetDataButMissingFromItsMembersIsAModuleTab() {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI parent = TestMember.member().fleetData(fleetData).build();
        FleetMemberAPI module = TestMember.member().fleetData(fleetData).build();
        when(fleetData.getMembersListCopy()).thenReturn(List.of(parent));

        assertFalse(RefitModuleTabs.isModuleTab(parent));
        assertTrue(RefitModuleTabs.isModuleTab(module));
    }

    @Test
    void aMemberWithoutFleetDataOrNoMemberIsNotAModuleTab() {
        assertFalse(RefitModuleTabs.isModuleTab(TestMember.create()));
        assertFalse(RefitModuleTabs.isModuleTab(null));
    }

    @Test
    void aModuleTabShowingADockedShipTakesThatShipsIdSoItsTreeOpens() {
        FleetMemberAPI moduleTab = moduleTab();
        ShipVariantAPI dockedVariant = taggedVariant("docked-core");

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());

            assertTrue(RefitModuleTabs.showsDockedShip(moduleTab, dockedVariant));
            RefitModuleTabs.adoptDockedShip(moduleTab, dockedVariant);
        }

        verify(moduleTab).setId("docked-core");
    }

    @Test
    void aModuleWithItsOwnModuleTreeIsNotADockedShip() {
        FleetMemberAPI moduleTab = moduleTab();
        String moduleRecordId = ShipRecords.moduleRecordId("parent-1", "WS0001");
        ShipVariantAPI moduleVariant = taggedVariant(moduleRecordId);

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find(moduleRecordId)).thenReturn(new ShipSkillData());

            assertFalse(RefitModuleTabs.showsDockedShip(moduleTab, moduleVariant));
            RefitModuleTabs.adoptDockedShip(moduleTab, moduleVariant);
        }

        verify(moduleTab, never()).setId(anyString());
    }

    @Test
    void aPlainModuleATagWithoutATreeOrAShipInTheFleetKeepsItsId() {
        FleetMemberAPI plainModule = moduleTab();
        FleetMemberAPI untreedModule = moduleTab();
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        FleetMemberAPI fleetMember = TestMember.member().fleetData(fleetData).build();
        when(fleetData.getMembersListCopy()).thenReturn(List.of(fleetMember));
        ShipVariantAPI plainVariant = TestVariant.create();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());

            assertFalse(RefitModuleTabs.showsDockedShip(plainModule, plainVariant));
            assertFalse(RefitModuleTabs.showsDockedShip(untreedModule, taggedVariant("sold")));
            assertFalse(RefitModuleTabs.showsDockedShip(fleetMember, taggedVariant("docked-core")));
            RefitModuleTabs.adoptDockedShip(plainModule, plainVariant);
            RefitModuleTabs.adoptDockedShip(untreedModule, taggedVariant("sold"));
            RefitModuleTabs.adoptDockedShip(fleetMember, taggedVariant("docked-core"));
        }

        verify(plainModule, never()).setId(anyString());
        verify(untreedModule, never()).setId(anyString());
        verify(fleetMember, never()).setId(anyString());
    }

    private static FleetMemberAPI moduleTab() {
        return TestMember.member().fleetData(mock(FleetDataAPI.class)).build();
    }

    private static ShipVariantAPI taggedVariant(String shipId) {
        return TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + shipId).build();
    }
}
