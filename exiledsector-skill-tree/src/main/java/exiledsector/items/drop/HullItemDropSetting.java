package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.skills.SkillTreeSetting;

public final class HullItemDropSetting {

    public static final String UNLOCK_LEVEL_FIELD_ID = "exiledSector_hullItemDropLevel";
    public static final int DEFAULT_UNLOCK_LEVEL = 1;
    public static final LevelGateSetting UNLOCK_LEVEL = new LevelGateSetting(UNLOCK_LEVEL_FIELD_ID, DEFAULT_UNLOCK_LEVEL);

    private HullItemDropSetting() {
    }

    public static void reloadSettings() {
        UNLOCK_LEVEL.reload();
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
