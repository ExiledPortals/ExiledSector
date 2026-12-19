package exiledsector.ui;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.ModuleLinks;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HullItemsRefitButtonTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final FleetMemberAPI parent = TestMember.member("parent").build();
    private final FleetDataAPI fleetData = fleetOf(parent);
    private final FleetMemberAPI moduleTab = TestMember.member().fleetData(fleetData).build();
    private final ShipVariantAPI linkedModule = TestVariant.variant()
            .tags(ModuleLinks.PARENT_TAG_PREFIX + "parent", ModuleLinks.SLOT_TAG_PREFIX + "WS0001").build();

    @AfterEach
    void tearDown() {
        HullUpgradesSetting.setModuleHullItemsForTests(HullUpgradesSetting.DEFAULT_MODULE_HULL_ITEMS);
    }

    private static FleetDataAPI fleetOf(FleetMemberAPI member) {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        return fleetData;
    }

    @Test
    void aModuleTabOpensItsParentsHullItemsWhileModulesShareThem() {
        when(parent.getFleetData()).thenReturn(fleetData);

        assertTrue(HullItemsRefitButton.opensOnParent(moduleTab, linkedModule));
        assertFalse(HullItemsRefitButton.opensOnParent(parent, parent.getVariant()));
    }

    @Test
    void aModuleTabOpensItsOwnHullItemsWhileModulesHoldTheirOwn() {
        HullUpgradesSetting.setModuleHullItemsForTests(true);

        assertFalse(HullItemsRefitButton.opensOnParent(moduleTab, linkedModule));
    }

    @Test
    void aDockedShipsModuleTabOpensItsOwnHullItems() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());

            assertFalse(HullItemsRefitButton.opensOnParent(moduleTab, dockedVariant));
        }
    }

    @Test
    void aModuleTabOpensNoPanelOfItsOwnWhileModulesShareHullItems() {
        HullItemsRefitButton button = new HullItemsRefitButton();

        assertFalse(button.hasPanel(moduleTab, linkedModule, null));
        HullUpgradesSetting.setModuleHullItemsForTests(true);
        assertTrue(button.hasPanel(moduleTab, linkedModule, null));
    }
}
