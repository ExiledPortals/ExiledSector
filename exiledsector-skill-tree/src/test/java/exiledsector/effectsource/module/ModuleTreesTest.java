package exiledsector.effectsource.module;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.progression.ShipLevelSystem;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import exiledsector.effectsource.SkillTreeHullMod;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleTreesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ShipSkillData atLevel(int level) {
        ShipSkillData data = new ShipSkillData();
        ShipLevelSystem.raiseToLevel(data, level, List.of());
        return data;
    }

    private static ShipVariantAPI moduleWithItsOwnTree(String moduleRecordId) {
        return TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + moduleRecordId).permaMods(SkillTreeHullMod.ID).build();
    }

    private static ShipVariantAPI dockedCore() {
        ShipSkillDataManager.get("docked-core");
        return TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();
    }

    private static ShipVariantAPI withHull(String hullId) {
        return TestVariant.variant().hullId(hullId).build();
    }

    private static ShipVariantAPI parent(VariantSource source, ShipVariantAPI... moduleVariants) {
        TestVariant parentVariant = TestVariant.variant().source(source);
        for (int slot = 0; slot < moduleVariants.length; slot++) {
            parentVariant.module("WS000" + (slot + 1), moduleVariants[slot]);
        }
        return parentVariant.build();
    }

    private static FleetMemberAPI member(String memberId, ShipVariantAPI variant) {
        return TestMember.member(memberId).variant(variant).build();
    }

    @Test
    void aModuleRecordIdNamesItsParentAndSlot() {
        String moduleRecordId = ModuleTrees.recordId("parent-1", "WS0003");

        assertTrue(ModuleTrees.isModuleRecordId(moduleRecordId));
        assertEquals("parent-1", ModuleTrees.parentIdOf(moduleRecordId));
        assertEquals("WS0003", ModuleTrees.slotIdOf(moduleRecordId));
        assertFalse(ModuleTrees.isModuleRecordId("parent-1"));
        assertNull(ModuleTrees.parentIdOf("parent-1"));
    }

    @Test
    void aModuleTakesItsParentsLevelXpAndMasterSchematic() {
        ShipSkillData parentData = atLevel(5);
        parentData.addXp(42f);
        parentData.unlockSkillTree();
        ShipSkillData moduleData = new ShipSkillData();

        assertTrue(ModuleTrees.mirrorProgress(parentData, moduleData, 0));

        assertEquals(5, moduleData.getLevel());
        assertEquals(5, moduleData.getBankedFreeAllocations());
        assertEquals(42f, moduleData.getXp());
        assertTrue(moduleData.isMasterSchematicd());
    }

    @Test
    void aModuleAboveItsParentsLevelDropsBackToIt() {
        ShipSkillData moduleData = atLevel(8);

        assertTrue(ModuleTrees.mirrorProgress(atLevel(3), moduleData, 0));

        assertEquals(3, moduleData.getLevel());
        assertEquals(3, moduleData.getBankedFreeAllocations());
    }

    @Test
    void aModuleAlreadyAtItsParentsLevelIsUnchanged() {
        assertFalse(ModuleTrees.mirrorProgress(atLevel(4), atLevel(4), 0));
    }

    @Test
    void aModuleNeverDropsBelowTheLevelFloor() {
        ShipSkillData moduleData = atLevel(6);

        assertFalse(ModuleTrees.mirrorProgress(atLevel(2), moduleData, 6));

        assertEquals(6, moduleData.getLevel());
    }

    @Test
    void modulesHoldingADockedShipKeepThatShipsTree() {
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, dockedCore(), TestVariant.create());
        FleetMemberAPI parent = member("parent", parentVariant);

        assertEquals(List.of("WS0002"), ModuleTrees.moduleSlots(parent, parentVariant));
    }

    @Test
    void aDockedShipIsFoundBySlotAndItsCarrierInTheFleet() {
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, dockedCore(), TestVariant.create());
        FleetMemberAPI parent = member("parent", parentVariant);
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(parent));

        assertEquals(Map.of("WS0001", "docked-core"), ModuleTrees.dockedShips(parent, parentVariant));
        assertSame(parent, ModuleTrees.dockedParentOf("docked-core"));
        assertNull(ModuleTrees.dockedParentOf("elsewhere"));
    }

    @Test
    void aModuleTabsVariantIsMatchedToItsSlotByIdentityThenTagThenAUniqueHull() {
        ShipVariantAPI left = withHull("left_plate");
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, left, withHull("right_plate"));
        ShipVariantAPI rightCopy = withHull("right_plate");
        ShipVariantAPI taggedCopy = withHull("right_plate");
        taggedCopy.addTag(ShipRecords.SHIP_TAG_PREFIX + ModuleTrees.recordId("parent", "WS0001"));

        assertEquals("WS0001", ModuleTrees.slotHolding("parent", parentVariant, left));
        assertEquals("WS0002", ModuleTrees.slotHolding("parent", parentVariant, rightCopy));
        assertEquals("WS0001", ModuleTrees.slotHolding("parent", parentVariant, taggedCopy));
        assertEquals("WS0002", ModuleTrees.slotHolding("other", parentVariant, taggedCopy));
    }

    @Test
    void aCopyOfOneOfSeveralIdenticalModulesMatchesNoSlot() {
        ShipVariantAPI second = withHull("plate");
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, withHull("plate"), second);

        assertEquals("WS0002", ModuleTrees.slotHolding("parent", parentVariant, second));
        assertNull(ModuleTrees.slotHolding("parent", parentVariant, withHull("plate")));
    }

    @Test
    void stockShipsAndModulesThemselvesHoldNoModuleTrees() {
        ShipVariantAPI stockParent = parent(VariantSource.STOCK, TestVariant.create());
        FleetMemberAPI parent = member("parent", stockParent);
        ShipVariantAPI refitParent = parent(VariantSource.REFIT, TestVariant.create());
        FleetMemberAPI moduleMember = member(ModuleTrees.recordId("parent", "WS0001"), refitParent);

        assertTrue(ModuleTrees.moduleSlots(parent, stockParent).isEmpty());
        assertTrue(ModuleTrees.moduleSlots(moduleMember, refitParent).isEmpty());
    }

    @Test
    void turningModuleTreesOffTakesTheModulesOwnTreeOff() {
        String moduleRecordId = ModuleTrees.recordId("parent", "WS0001");
        ShipVariantAPI module = moduleWithItsOwnTree(moduleRecordId);
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, module);
        FleetMemberAPI parent = member("parent", parentVariant);
        assertTrue(ModuleTrees.hasOwnTrees(parentVariant));

        assertTrue(ModuleTrees.sync(parent, parentVariant));

        assertNull(ShipRecords.taggedShipId(module));
        assertFalse(module.getPermaMods().contains(SkillTreeHullMod.ID));
        assertFalse(ModuleTrees.hasOwnTrees(parentVariant));
    }

    @Test
    void aDockedShipsTreeIsLeftAloneWhenModuleTreesAreOff() {
        ShipVariantAPI docked = moduleWithItsOwnTree("docked-core");
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, docked);
        FleetMemberAPI parent = member("parent", parentVariant);

        assertFalse(ModuleTrees.sync(parent, parentVariant));

        assertEquals("docked-core", ShipRecords.taggedShipId(docked));
    }

    @Test
    void theTreeMemberOfARecordHeldAtACarrierIsTheDockedShipNotTheCarrier() {
        ShipVariantAPI dockedVariant = dockedCore();
        ShipVariantAPI parentVariant = parent(VariantSource.REFIT, dockedVariant);
        FleetMemberAPI parent = member("parent", parentVariant);
        FleetMemberAPI dockedStandIn = member("docked-core", dockedVariant);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createFleetMember(FleetMemberType.SHIP, dockedVariant)).thenReturn(dockedStandIn);
        game.global().when(Global::getFactory).thenReturn(factory);

        assertSame(parent, ModuleTrees.treeMember("parent", parent));
        assertSame(dockedStandIn, ModuleTrees.treeMember("docked-core", parent));
        assertNull(ModuleTrees.treeMember(ModuleTrees.recordId("another-parent", "WS0001"), parent));
        assertNull(ModuleTrees.treeMember("elsewhere", parent));
    }
}
