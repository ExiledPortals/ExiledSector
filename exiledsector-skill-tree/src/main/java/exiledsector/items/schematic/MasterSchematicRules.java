package exiledsector.items.schematic;

import exiledsector.items.ItemStore;
import exiledsector.skills.shiptree.ShipSkillData;

public final class MasterSchematicRules {

    public enum Block {NOT_REQUIRED, TREE_ALREADY_OPEN, NONE_IN_STORAGE}

    private MasterSchematicRules() {
    }

    public static Block block(ShipSkillData shipData, int schematicsInStorage) {
        if (!MasterSchematic.required()) {
            return Block.NOT_REQUIRED;
        }
        if (shipData.isMasterSchematicd()) {
            return Block.TREE_ALREADY_OPEN;
        }
        return schematicsInStorage <= 0 ? Block.NONE_IN_STORAGE : null;
    }

    public static boolean use(ShipSkillData shipData, ItemStore store) {
        if (block(shipData, store.masterSchematicCount()) != null || !store.takeMasterSchematic()) {
            return false;
        }
        shipData.unlockSkillTree();
        MasterSchematic.changed();
        return true;
    }
}
