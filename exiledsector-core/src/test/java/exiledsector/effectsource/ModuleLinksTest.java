package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ModuleLinksTest {

    private static FleetMemberAPI member(String id, ShipVariantAPI ownVariant) {
        return TestMember.member(id).variant(ownVariant).fleetData(mock(FleetDataAPI.class)).build();
    }

    private static ShipVariantAPI variant(VariantSource source) {
        return TestVariant.variant().source(source).build();
    }

    private static ShipVariantAPI parentOf(ShipVariantAPI module) {
        return TestVariant.variant().module("WS0001", module).build();
    }

    private static boolean linkedTo(ShipVariantAPI moduleVariant, String parentMemberId) {
        return moduleVariant.getPermaMods().contains(ModuleHullMod.ID) && parentMemberId.equals(ModuleLinks.parentId(moduleVariant));
    }

    @Test
    void everyModuleSlotGetsTheHullModAndTheParentAndSlotTags() {
        ShipVariantAPI front = TestVariant.create();
        ShipVariantAPI rear = TestVariant.create();
        ShipVariantAPI parent = TestVariant.variant().module("WS0001", front).module("WS0002", rear).build();

        ModuleLinks.sync(member("parent", parent), parent);

        assertTrue(linkedTo(front, "parent"));
        assertTrue(linkedTo(rear, "parent"));
        assertEquals(Set.of(ModuleLinks.PARENT_TAG_PREFIX + "parent", ModuleLinks.SLOT_TAG_PREFIX + "WS0001"), front.getTags());
        assertEquals(ShipRecords.moduleRecordId("parent", "WS0002"), ModuleLinks.moduleRecordId(rear));
    }

    @Test
    void aStockModuleVariantIsClonedToRefitBeforeItIsStored() {
        ShipVariantAPI stockModule = variant(VariantSource.STOCK);
        ShipVariantAPI clonedModule = variant(VariantSource.STOCK);
        when(stockModule.clone()).thenReturn(clonedModule);
        ShipVariantAPI parent = parentOf(stockModule);

        ModuleLinks.sync(member("parent", parent), parent);

        verify(clonedModule).setSource(VariantSource.REFIT);
        verify(parent).setModuleVariant("WS0001", clonedModule);
        assertSame(clonedModule, parent.getModuleVariant("WS0001"));
        assertTrue(linkedTo(clonedModule, "parent"));
        verify(stockModule, never()).addTag(anyString());
        verify(stockModule, never()).addPermaMod(anyString());
    }

    @Test
    void aSharedEmptyHullModuleVariantIsClonedToo() {
        ShipVariantAPI hullModule = variant(VariantSource.HULL);
        ShipVariantAPI clonedModule = variant(VariantSource.HULL);
        when(hullModule.clone()).thenReturn(clonedModule);
        ShipVariantAPI parent = parentOf(hullModule);

        ModuleLinks.sync(member("parent", parent), parent);

        verify(clonedModule).setSource(VariantSource.REFIT);
        assertTrue(linkedTo(clonedModule, "parent"));
        assertNull(ModuleLinks.parentId(hullModule));
    }

    @Test
    void aLinkToAnOldParentIdIsReplaced() {
        ShipVariantAPI module = TestVariant.linkedModule("old-parent");
        ShipVariantAPI parent = parentOf(module);

        ModuleLinks.sync(member("new-parent", parent), parent);

        assertTrue(linkedTo(module, "new-parent"));
        assertEquals(Set.of(ModuleLinks.PARENT_TAG_PREFIX + "new-parent", ModuleLinks.SLOT_TAG_PREFIX + "WS0001"), module.getTags());
    }

    @Test
    void aModuleWithATreeOfItsOwnIsLeftUnlinked() {
        ShipVariantAPI dockedShip = TestVariant.linkedModule("parent");
        dockedShip.addTag(ShipRecords.SHIP_TAG_PREFIX + "docked");
        ShipVariantAPI parent = parentOf(dockedShip);

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked")).thenReturn(new ShipSkillData());
            ModuleLinks.sync(member("parent", parent), parent);
        }

        assertNull(ModuleLinks.parentId(dockedShip));
        assertFalse(dockedShip.getPermaMods().contains(ModuleHullMod.ID));
        assertTrue(dockedShip.getTags().contains(ShipRecords.SHIP_TAG_PREFIX + "docked"));
    }

    @Test
    void aStockParentVariantIsNeverEdited() {
        ShipVariantAPI stockModule = variant(VariantSource.STOCK);
        ShipVariantAPI parent = TestVariant.variant().source(VariantSource.STOCK).module("WS0001", stockModule).build();

        ModuleLinks.sync(member("parent", parent), parent);

        verify(parent, never()).setModuleVariant(anyString(), Mockito.any());
        verify(stockModule, never()).clone();
        assertNull(ModuleLinks.parentId(stockModule));
    }

    @Test
    void theVariantBeingEditedIsLinkedBesideTheMembersOwn() {
        ShipVariantAPI savedModule = TestVariant.create();
        ShipVariantAPI editedModule = TestVariant.create();
        ShipVariantAPI saved = parentOf(savedModule);
        ShipVariantAPI edited = parentOf(editedModule);

        ModuleLinks.sync(member("parent", saved), edited);

        assertTrue(linkedTo(savedModule, "parent"));
        assertTrue(linkedTo(editedModule, "parent"));
    }

    @Test
    void aMemberOutsideAnyFleetLinksNothingBecauseItIsOnlyAStandIn() {
        ShipVariantAPI module = TestVariant.create();
        ShipVariantAPI parent = parentOf(module);
        FleetMemberAPI simulatorCopy = member("fresh-id", parent);
        when(simulatorCopy.getFleetData()).thenReturn(null);

        ModuleLinks.sync(simulatorCopy, parent);

        assertNull(ModuleLinks.parentId(module));
    }

    @Test
    void aFleetMembersOwnVariantDropsALinkItCarriedAsAModule() {
        ShipVariantAPI ejectedShip = TestVariant.linkedModule("old-parent");
        FleetMemberAPI ejected = member("ejected", ejectedShip);
        when(ejected.getFleetData().getMembersListCopy()).thenReturn(List.of(ejected));

        ModuleLinks.sync(ejected, ejectedShip);

        assertNull(ModuleLinks.parentId(ejectedShip));
        assertFalse(ejectedShip.getPermaMods().contains(ModuleHullMod.ID));
    }

    @Test
    void aModuleCarryingTheCoreHullModKeepsItsLinkWhileItIsBuiltAsAModule() {
        ShipVariantAPI dockedShip = TestVariant.linkedModule("parent");

        ModuleLinks.sync(member("temp", dockedShip), dockedShip);

        assertEquals("parent", ModuleLinks.parentId(dockedShip));
        assertTrue(dockedShip.getPermaMods().contains(ModuleHullMod.ID));
    }
}
