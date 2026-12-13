package exiledsector.ui;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import exiledsector.effects.ModuleLinks;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModularHullTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ShipVariantAPI linkedModule(String slotId) {
        return TestVariant.variant().tags(ModuleLinks.PARENT_TAG_PREFIX + "parent", ModuleLinks.SLOT_TAG_PREFIX + slotId).build();
    }

    private static ShipVariantAPI dockedShip(String dockedShipId) {
        ShipSkillDataManager.get(dockedShipId);
        return TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + dockedShipId).build();
    }

    private FleetMemberAPI parentInFleet(ShipVariantAPI... moduleVariants) {
        TestVariant parentVariant = TestVariant.variant();
        for (int slot = 0; slot < moduleVariants.length; slot++) {
            parentVariant.module("WS000" + (slot + 1), moduleVariants[slot]);
        }
        FleetMemberAPI parent = TestMember.member("parent").variant(parentVariant.build()).build();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(parent));
        return parent;
    }

    @Test
    void modulesSharingTheirParentsHullItemsLeaveNothingToSelect() {
        FleetMemberAPI parent = parentInFleet(linkedModule("WS0001"));

        assertNull(ModularHull.of(parent, parent.getVariant(), null));
    }

    @Test
    void modulesWithTheirOwnHullItemsCanBeSelectedFromTheParent() {
        HullUpgradesSetting.setModuleHullItemsForTests(true);
        FleetMemberAPI parent = parentInFleet(linkedModule("WS0001"), TestVariant.create(), linkedModule("WS0003"));

        ModularHull modularHull = ModularHull.of(parent, parent.getVariant(), null);

        assertEquals(List.of("WS0001", "WS0003"), modularHull.moduleSlots());
        assertSame(parent, modularHull.parentMember());
        assertSame(parent, modularHull.ship(null).member());
        assertNull(modularHull.ship("WS0002"));
    }

    @Test
    void aDockedShipCanBeSelectedEvenWhileModulesShareTheirParentsHullItems() {
        FleetMemberAPI parent = parentInFleet(linkedModule("WS0001"), dockedShip("docked-core"));

        assertEquals(List.of("WS0002"), ModularHull.of(parent, parent.getVariant(), null).moduleSlots());
    }

    @Test
    void aShownModuleFindsItsParentAndKeepsItsOwnMemberForItsSlot() {
        HullUpgradesSetting.setModuleHullItemsForTests(true);
        ShipVariantAPI moduleVariant = linkedModule("WS0001");
        FleetMemberAPI parent = parentInFleet(moduleVariant);
        FleetMemberAPI moduleTab = TestMember.member(ShipRecords.moduleRecordId("parent", "WS0001")).variant(moduleVariant).build();

        ModularHull modularHull = ModularHull.of(moduleTab, moduleVariant, null);

        assertSame(parent, modularHull.parentMember());
        assertEquals("WS0001", modularHull.slotOf(moduleTab));
        assertSame(moduleTab, modularHull.ship("WS0001").member());
        assertNull(modularHull.slotOf(parent));
    }

    @Test
    void aShownDockedShipFindsTheShipCarryingIt() {
        ShipVariantAPI dockedVariant = dockedShip("docked-core");
        FleetMemberAPI parent = parentInFleet(dockedVariant);
        FleetMemberAPI dockedTab = TestMember.member("docked-core").variant(dockedVariant).build();

        ModularHull modularHull = ModularHull.of(dockedTab, dockedVariant, null);

        assertSame(parent, modularHull.parentMember());
        assertEquals("WS0001", modularHull.slotOf(dockedTab));
    }

    @Test
    void selectingAModuleBuildsAMemberUnderItsHullItemsRecord() {
        HullUpgradesSetting.setModuleHullItemsForTests(true);
        ShipVariantAPI moduleVariant = linkedModule("WS0001");
        FleetMemberAPI parent = parentInFleet(moduleVariant);
        FleetMemberAPI built = TestMember.member().variant(moduleVariant).build();
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createFleetMember(FleetMemberType.SHIP, moduleVariant)).thenReturn(built);
        game.global().when(Global::getFactory).thenReturn(factory);
        ModularHull modularHull = ModularHull.of(parent, parent.getVariant(), null);

        ModularHull.PartShip moduleShip = modularHull.ship("WS0001");

        assertSame(built, moduleShip.member());
        assertSame(moduleVariant, moduleShip.variant());
        assertEquals(ShipRecords.moduleRecordId("parent", "WS0001"), built.getId());
        assertSame(moduleShip, modularHull.ship("WS0001"));
        assertSame(modularHull, ModularHull.of(built, moduleVariant, modularHull));
    }
}
