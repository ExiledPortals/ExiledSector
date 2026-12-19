package exiledsector.items.hull;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.ModSettings;
import exiledsector.items.drop.LevelGateSetting;
import exiledsector.items.schematic.MasterSchematicActivation;
import exiledsector.skills.SkillTreeSetting;

public final class HullUpgradesSetting {

    public static final String UNLOCK_LEVEL_FIELD_ID = "exiledSector_hullUpgradesUnlockLevel";
    public static final int DEFAULT_UNLOCK_LEVEL = LevelGateSetting.DEFAULT_LEVEL;
    public static final LevelGateSetting UNLOCK_LEVEL = new LevelGateSetting(UNLOCK_LEVEL_FIELD_ID);
    public static final String MASTER_SCHEMATICS_FIELD_ID = "exiledSector_masterSchematicsRequired";
    public static final boolean DEFAULT_MASTER_SCHEMATICS_REQUIRED = false;

    private static volatile boolean masterSchematicsRequiredSetting = DEFAULT_MASTER_SCHEMATICS_REQUIRED;

    private HullUpgradesSetting() {
    }

    public static void reloadSettings() {
        UNLOCK_LEVEL.reload();
        boolean masterSchematicsRequired = ModSettings.booleanOr(MASTER_SCHEMATICS_FIELD_ID, DEFAULT_MASTER_SCHEMATICS_REQUIRED);
        boolean masterSchematicsChanged = masterSchematicsRequired != masterSchematicsRequiredSetting;
        masterSchematicsRequiredSetting = masterSchematicsRequired;
        if (masterSchematicsChanged) {
            MasterSchematicActivation.settingChanged();
        }
    }

    public static boolean masterSchematicsRequired() {
        return SkillTreeSetting.enabled() && masterSchematicsRequiredSetting;
    }

    public static int unlockLevel() {
        return UNLOCK_LEVEL.level();
    }

    public static boolean hullItemDropsOpen(SectorAPI sector) {
        MutableCharacterStatsAPI playerStats = sector == null ? null : sector.getPlayerStats();
        return playerStats != null && hullItemDropsOpen(playerStats.getLevel());
    }

    public static boolean hullItemDropsOpen(int playerLevel) {
        return SkillTreeSetting.enabled() && playerLevel >= unlockLevel();
    }
}
