package exiledsector.items.schematic;

import exiledsector.items.ItemStore;
import exiledsector.items.hull.HullUpgradeRules;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MasterSchematicRulesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private final ItemStore store = new ItemStore();

    @BeforeEach
    void setUp() {
        MasterSchematic.requiredWhen(HullUpgradesSetting::masterSchematicsRequired);
        requireMasterSchematics(true);
    }

    private void requireMasterSchematics(boolean required) {
        game.luna().set(HullUpgradesSetting.MASTER_SCHEMATICS_FIELD_ID, required);
        HullUpgradesSetting.reloadSettings();
    }

    private static ShipSkillData shipWithNodes(int nodeCount) {
        ShipSkillData shipData = new ShipSkillData();
        for (int node = 0; node < nodeCount; node++) {
            shipData.getAllocatedNodeIds().add("node_" + node);
        }
        return shipData;
    }

    @Test
    void masterSchematicsAreOnlyRequiredWhileTheSkillTreeIsOn() {
        assertTrue(MasterSchematic.required());

        game.luna().set(SkillTreeSetting.ENABLED_FIELD_ID, false);
        SkillTreeSetting.reloadSettings();

        assertFalse(MasterSchematic.required());
        assertTrue(MasterSchematic.treeOpen(new ShipSkillData()));
    }

    @Test
    void aMasterSchematicOpensTheShipAndIsUsedUp() {
        ShipSkillData shipData = new ShipSkillData();
        store.addMasterSchematics(2);

        assertNull(HullUpgradeRules.masterSchematicBlock(shipData, store.masterSchematicCount()));
        assertTrue(HullUpgradeRules.applyMasterSchematic(shipData, store));

        assertTrue(shipData.isMasterSchematicd());
        assertEquals(1, store.masterSchematicCount());
        assertEquals(HullUpgradeRules.MasterSchematicBlock.ALREADY_UNLOCKED, HullUpgradeRules.masterSchematicBlock(shipData, 1));
        assertFalse(HullUpgradeRules.applyMasterSchematic(shipData, store));
        assertEquals(1, store.masterSchematicCount());
    }

    @Test
    void aMasterSchematicIsRefusedWithoutOneInStorageOrWhileNotRequired() {
        ShipSkillData shipData = new ShipSkillData();

        assertEquals(HullUpgradeRules.MasterSchematicBlock.NONE_IN_STORAGE, HullUpgradeRules.masterSchematicBlock(shipData, 0));
        assertFalse(HullUpgradeRules.applyMasterSchematic(shipData, store));

        requireMasterSchematics(false);
        store.addMasterSchematics(1);
        assertEquals(HullUpgradeRules.MasterSchematicBlock.NOT_REQUIRED, HullUpgradeRules.masterSchematicBlock(shipData, 1));
        assertFalse(HullUpgradeRules.applyMasterSchematic(shipData, store));
        assertEquals(1, store.masterSchematicCount());
        assertFalse(shipData.isMasterSchematicd());
    }

    @Test
    void switchingOnUnlocksEveryShipThatAlreadyHasNodesBesidesItsRoot() {
        ShipSkillData rootOnly = shipWithNodes(1);
        ShipSkillData built = shipWithNodes(3);
        ShipSkillData npcBuild = shipWithNodes(3);
        npcBuild.markNpcBuild();

        assertEquals(1, MasterSchematicActivation.unlockShipsWithNodes(List.of(rootOnly, built, npcBuild)));

        assertFalse(rootOnly.isMasterSchematicd());
        assertTrue(built.isMasterSchematicd());
        assertFalse(npcBuild.isMasterSchematicd());
    }

    @Test
    void aSaveWithNoUnlockedShipGetsOneStarterMasterSchematicOnce() {
        ShipSkillDataManager.put("fresh", shipWithNodes(1));

        MasterSchematicActivation.sync(game.sector());
        assertEquals(1, ItemStore.get().masterSchematicCount());

        requireMasterSchematics(false);
        MasterSchematicActivation.sync(game.sector());
        requireMasterSchematics(true);
        MasterSchematicActivation.sync(game.sector());

        assertEquals(1, ItemStore.get().masterSchematicCount());
    }

    @Test
    void aSaveWhoseShipsAlreadyHaveNodesGetsNoStarterMasterSchematic() {
        ShipSkillData built = shipWithNodes(4);
        ShipSkillDataManager.put("veteran", built);

        MasterSchematicActivation.sync(game.sector());

        assertTrue(built.isMasterSchematicd());
        assertEquals(0, ItemStore.get().masterSchematicCount());
    }

    @Test
    void aShipCapturedWhileMasterSchematicsAreOnIsNotUnlockedByALaterLoad() {
        MasterSchematicActivation.sync(game.sector());
        ShipSkillData captured = shipWithNodes(5);
        ShipSkillDataManager.put("captured", captured);

        MasterSchematicActivation.sync(game.sector());

        assertFalse(captured.isMasterSchematicd());
    }
}
