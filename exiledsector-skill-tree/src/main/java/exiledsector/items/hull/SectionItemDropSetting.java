package exiledsector.items.hull;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.items.drop.LevelGateSetting;
import exiledsector.skills.SkillTreeSetting;

public final class SectionItemDropSetting {

    public static final String UNLOCK_LEVEL_FIELD_ID = "exiledSector_hullItemDropLevel";
    public static final int DEFAULT_UNLOCK_LEVEL = 1;
    public static final LevelGateSetting UNLOCK_LEVEL = new LevelGateSetting(UNLOCK_LEVEL_FIELD_ID, DEFAULT_UNLOCK_LEVEL);

    private SectionItemDropSetting() {
    }

    public static void reloadSettings() {
        UNLOCK_LEVEL.reload();
    }

    public static int unlockLevel() {
        return UNLOCK_LEVEL.level();
    }

    public static boolean sectionItemDropsOpen(SectorAPI sector) {
        MutableCharacterStatsAPI playerStats = sector == null ? null : sector.getPlayerStats();
        return playerStats != null && sectionItemDropsOpen(playerStats.getLevel());
    }

    public static boolean sectionItemDropsOpen(int playerLevel) {
        return SkillTreeSetting.enabled() && playerLevel >= unlockLevel();
    }
}
