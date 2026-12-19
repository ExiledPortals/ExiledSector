package exiledsector.items.hull;

import exiledsector.items.ItemStore;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.skills.ShipSkillData;

public final class HullUpgradeRules {

    public enum MasterSchematicBlock {NOT_REQUIRED, ALREADY_UNLOCKED, NONE_IN_STORAGE}

    private HullUpgradeRules() {
    }

    public static MasterSchematicBlock masterSchematicBlock(ShipSkillData shipData, int schematicsInStorage) {
        if (!MasterSchematic.required()) {
            return MasterSchematicBlock.NOT_REQUIRED;
        }
        if (shipData.isMasterSchematicd()) {
            return MasterSchematicBlock.ALREADY_UNLOCKED;
        }
        return schematicsInStorage <= 0 ? MasterSchematicBlock.NONE_IN_STORAGE : null;
    }

    public static boolean applyMasterSchematic(ShipSkillData shipData, ItemStore store) {
        if (masterSchematicBlock(shipData, store.masterSchematicCount()) != null || !store.takeMasterSchematic()) {
            return false;
        }
        shipData.unlockSkillTree();
        MasterSchematic.changed();
        return true;
    }
}
