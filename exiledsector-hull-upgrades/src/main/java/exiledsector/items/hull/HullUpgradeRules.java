package exiledsector.items.hull;

import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.custody.SocketCustody;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;

import java.util.Map;

public final class HullUpgradeRules {

    public enum UnlockBlock {NO_POINTS, ALREADY_UNLOCKED, UNMET_REQUIREMENT}

    public enum UpgradeBlock {STAR_CHART_PROGRESS, NOT_UPGRADABLE, AT_MAX_POINTS, AT_OR_ABOVE_TIER, NONE_IN_STORAGE}

    public enum MasterSchematicBlock {NOT_REQUIRED, ALREADY_UNLOCKED, NONE_IN_STORAGE}

    public enum SocketBlock {WRONG_SECTION, SECTION_LOCKED, UNMET_REQUIREMENT}

    private HullUpgradeRules() {
    }

    public static UpgradeBlock upgradeBlock(ShipSkillData shipData, RefitSchematic schematic, int schematicsInStorage) {
        if (!HullUpgradePoints.schematicsInUse()) {
            return UpgradeBlock.STAR_CHART_PROGRESS;
        }
        int shipPoints = HullUpgradePoints.of(shipData);
        if (shipPoints < HullUpgradePoints.STARTING_POINTS) {
            return UpgradeBlock.NOT_UPGRADABLE;
        }
        if (shipPoints >= HullUpgradePoints.MOST_POINTS) {
            return UpgradeBlock.AT_MAX_POINTS;
        }
        if (shipPoints >= schematic.points()) {
            return UpgradeBlock.AT_OR_ABOVE_TIER;
        }
        return schematicsInStorage <= 0 ? UpgradeBlock.NONE_IN_STORAGE : null;
    }

    public static boolean applySchematic(ShipSkillData shipData, RefitSchematic schematic, ItemStore store) {
        if (upgradeBlock(shipData, schematic, store.schematicCount(schematic)) != null || !store.takeSchematic(schematic)) {
            return false;
        }
        shipData.setStoredHullUpgradePoints(schematic.points());
        return true;
    }

    public static boolean canCraftSchematic(RefitSchematic schematic, int ingredientsInStorage) {
        return schematic.craftedFrom() != null && ingredientsInStorage >= RefitSchematic.CRAFTING_COST;
    }

    public static boolean craftSchematic(RefitSchematic schematic, ItemStore store) {
        RefitSchematic ingredient = schematic.craftedFrom();
        if (ingredient == null || !store.takeSchematics(ingredient, RefitSchematic.CRAFTING_COST)) {
            return false;
        }
        store.addSchematics(schematic, 1);
        return true;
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

    public static UnlockBlock unlockBlock(ShipSkillData shipData, ShipSection section, ShipProfile currentFit) {
        if (shipData.isSectionUnlocked(section.id())) {
            return UnlockBlock.ALREADY_UNLOCKED;
        }
        if (ShipSections.unmetRequirement(section, currentFit) != null) {
            return UnlockBlock.UNMET_REQUIREMENT;
        }
        return HullUpgradePoints.unspent(shipData) <= 0 ? UnlockBlock.NO_POINTS : null;
    }

    public static boolean unlock(ShipSkillData shipData, ShipSection section, ShipProfile currentFit) {
        return unlockBlock(shipData, section, currentFit) == null && shipData.unlockSection(section.id());
    }

    public static boolean lock(ShipSkillData shipData, ShipSection section) {
        if (!shipData.isSectionUnlocked(section.id())) {
            return false;
        }
        shipData.lockSection(section.id());
        return true;
    }

    public static SocketBlock socketBlock(ShipSkillData shipData, ShipSection section, Item item, ShipProfile currentFit) {
        if (!(item instanceof HullItem hullItem) || !hullItem.canSocketInto(section)) {
            return SocketBlock.WRONG_SECTION;
        }
        if (!shipData.isSectionUnlocked(section.id())) {
            return SocketBlock.SECTION_LOCKED;
        }
        return hullItem.unmetRequirement(currentFit) != null ? SocketBlock.UNMET_REQUIREMENT : null;
    }

    public static boolean canSocket(ShipSkillData shipData, ShipSection section, Item item, ShipProfile currentFit,
                                    Map<String, ShipSkillData> shipDataById) {
        return socketBlock(shipData, section, item, currentFit) == null && !SocketCustody.isInstalled(shipDataById, item);
    }

    public static boolean socket(ShipSkillData shipData, ShipSection section, Item item, ShipProfile currentFit,
                                 Map<String, ShipSkillData> shipDataById) {
        return canSocket(shipData, section, item, currentFit, shipDataById) && shipData.installInSection(section.id(), item.id());
    }
}
