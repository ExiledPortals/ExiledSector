package exiledsector.ui;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SkillTreeRefitButtonTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final SkillTreeRefitButton button = new SkillTreeRefitButton();
    private final FleetMemberAPI parent = TestMember.create();
    private final FleetDataAPI fleetData = fleetOf(parent);
    private final FleetMemberAPI module = TestMember.member().fleetData(fleetData).build();

    private static FleetDataAPI fleetOf(FleetMemberAPI member) {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        return fleetData;
    }

    @Test
    void aPlainModuleTabOpensItsParentsTree() {
        when(parent.getFleetData()).thenReturn(fleetData);
        ShipVariantAPI plainVariant = TestVariant.create();

        assertTrue(button.hasPanel(parent, null, null));
        assertTrue(button.hasPanel(module, plainVariant, null));
        assertFalse(SkillTreeRefitButton.opensThroughParent(parent, null));
        assertTrue(SkillTreeRefitButton.opensThroughParent(module, plainVariant));
    }

    @Test
    void aModuleWithItsOwnModuleTreeOpensItsParentsTreeToo() {
        String moduleRecordId = ShipRecords.moduleRecordId("parent-1", "WS0001");
        ShipVariantAPI moduleVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + moduleRecordId).build();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find(moduleRecordId)).thenReturn(new ShipSkillData());

            assertTrue(SkillTreeRefitButton.opensThroughParent(module, moduleVariant));
        }
    }

    @Test
    void opensOnTheModuleTabOfAShipDockedWithATreeOfItsOwn() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());

            assertTrue(button.hasPanel(module, dockedVariant, null));
            assertFalse(SkillTreeRefitButton.opensThroughParent(module, dockedVariant));
        }
    }
}
