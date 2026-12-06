package exiledsector.effects;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.MockSector;
import exiledsector.MockShips;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.progression.ShipLevelSystem;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(ClearedSkillTreeExtension.class)
class ModuleTreesTest {

    private MockSector mockSector;
    private MockedStatic<LunaSettings> lunaSettings;

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        lunaSettings = Mockito.mockStatic(LunaSettings.class);
    }

    @AfterEach
    void tearDown() {
        lunaSettings.close();
        mockSector.close();
        ModuleTrees.clearCache();
    }

    private static ShipSkillData atLevel(int level) {
        ShipSkillData data = new ShipSkillData();
        ShipLevelSystem.raiseToLevel(data, level, List.of());
        return data;
    }

    private static ShipVariantAPI moduleWithItsOwnTree(String moduleRecordId) {
        ShipVariantAPI module = ModuleVariants.variant(VariantSource.REFIT);
        module.addTag(ShipRecords.SHIP_TAG_PREFIX + moduleRecordId);
        module.addPermaMod(SkillTreeHullMod.ID);
        Set<String> hullMods = new LinkedHashSet<>(module.getPermaMods());
        when(module.getHullMods()).thenReturn(hullMods);
        return module;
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
        ShipVariantAPI docked = ModuleVariants.variant(VariantSource.REFIT);
        docked.addTag(ShipRecords.SHIP_TAG_PREFIX + "docked-core");
        ShipSkillDataManager.get("docked-core");
        ShipVariantAPI plain = ModuleVariants.variant(VariantSource.REFIT);
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", docked, "WS0002", plain));
        FleetMemberAPI parent = MockShips.member("parent").variant(parentVariant).build();

        assertEquals(List.of("WS0002"), ModuleTrees.moduleSlots(parent, parentVariant));
    }

    @Test
    void aDockedShipIsFoundBySlotAndItsCarrierInTheFleet() {
        ShipVariantAPI docked = ModuleVariants.variant(VariantSource.REFIT);
        docked.addTag(ShipRecords.SHIP_TAG_PREFIX + "docked-core");
        ShipSkillDataManager.get("docked-core");
        ShipVariantAPI plain = ModuleVariants.variant(VariantSource.REFIT);
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", docked, "WS0002", plain));
        FleetMemberAPI parent = MockShips.member("parent").variant(parentVariant).build();
        FleetDataAPI fleetData = Mockito.mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(parent));
        when(mockSector.playerFleet().getFleetData()).thenReturn(fleetData);

        assertEquals(Map.of("WS0001", "docked-core"), ModuleTrees.dockedShips(parent, parentVariant));
        assertSame(parent, ModuleTrees.dockedParentOf("docked-core"));
        assertNull(ModuleTrees.dockedParentOf("elsewhere"));
    }

    @Test
    void aModuleTabsVariantIsMatchedToItsSlotByIdentityThenTagThenAUniqueHull() {
        ShipVariantAPI left = withHull(ModuleVariants.variant(VariantSource.REFIT), "left_plate");
        ShipVariantAPI right = withHull(ModuleVariants.variant(VariantSource.REFIT), "right_plate");
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", left, "WS0002", right));
        ShipVariantAPI rightCopy = withHull(ModuleVariants.variant(VariantSource.REFIT), "right_plate");
        ShipVariantAPI taggedCopy = withHull(ModuleVariants.variant(VariantSource.REFIT), "right_plate");
        taggedCopy.addTag(ShipRecords.SHIP_TAG_PREFIX + ModuleTrees.recordId("parent", "WS0001"));

        assertEquals("WS0001", ModuleTrees.slotHolding("parent", parentVariant, left));
        assertEquals("WS0002", ModuleTrees.slotHolding("parent", parentVariant, rightCopy));
        assertEquals("WS0001", ModuleTrees.slotHolding("parent", parentVariant, taggedCopy));
        assertEquals("WS0002", ModuleTrees.slotHolding("other", parentVariant, taggedCopy));
    }

    @Test
    void aCopyOfOneOfSeveralIdenticalModulesMatchesNoSlot() {
        ShipVariantAPI first = withHull(ModuleVariants.variant(VariantSource.REFIT), "plate");
        ShipVariantAPI second = withHull(ModuleVariants.variant(VariantSource.REFIT), "plate");
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", first, "WS0002", second));

        assertEquals("WS0002", ModuleTrees.slotHolding("parent", parentVariant, second));
        assertNull(ModuleTrees.slotHolding("parent", parentVariant, withHull(ModuleVariants.variant(VariantSource.REFIT), "plate")));
    }

    private static ShipVariantAPI withHull(ShipVariantAPI variant, String hullId) {
        ShipHullSpecAPI hullSpec = Mockito.mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullId()).thenReturn(hullId);
        when(variant.getHullSpec()).thenReturn(hullSpec);
        return variant;
    }

    @Test
    void stockShipsAndModulesThemselvesHoldNoModuleTrees() {
        ShipVariantAPI stockParent = ModuleVariants.parent(VariantSource.STOCK, Map.of("WS0001", ModuleVariants.variant(VariantSource.REFIT)));
        FleetMemberAPI parent = MockShips.member("parent").variant(stockParent).build();
        ShipVariantAPI refitParent = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", ModuleVariants.variant(VariantSource.REFIT)));
        FleetMemberAPI moduleMember = MockShips.member(ModuleTrees.recordId("parent", "WS0001")).variant(refitParent).build();

        assertTrue(ModuleTrees.moduleSlots(parent, stockParent).isEmpty());
        assertTrue(ModuleTrees.moduleSlots(moduleMember, refitParent).isEmpty());
    }

    @Test
    void turningModuleTreesOffTakesTheModulesOwnTreeOff() {
        String moduleRecordId = ModuleTrees.recordId("parent", "WS0001");
        ShipVariantAPI module = moduleWithItsOwnTree(moduleRecordId);
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", module));
        FleetMemberAPI parent = MockShips.member("parent").variant(parentVariant).build();
        assertTrue(ModuleTrees.hasOwnTrees(parentVariant));

        assertTrue(ModuleTrees.sync(parent, parentVariant));

        assertNull(ShipRecords.taggedShipId(module));
        assertFalse(module.getPermaMods().contains(SkillTreeHullMod.ID));
        assertFalse(ModuleTrees.hasOwnTrees(parentVariant));
    }

    @Test
    void aDockedShipsTreeIsLeftAloneWhenModuleTreesAreOff() {
        ShipVariantAPI docked = moduleWithItsOwnTree("docked-core");
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", docked));
        FleetMemberAPI parent = MockShips.member("parent").variant(parentVariant).build();

        assertFalse(ModuleTrees.sync(parent, parentVariant));

        assertEquals("docked-core", ShipRecords.taggedShipId(docked));
    }
}
