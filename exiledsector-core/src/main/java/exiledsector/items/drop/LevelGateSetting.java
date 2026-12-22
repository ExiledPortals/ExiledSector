package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.ModSettings;
import exiledsector.ui.SettingsPage;

public final class LevelGateSetting {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 15;

    private final String fieldId;
    private final int defaultLevel;
    private volatile int level;

    public LevelGateSetting(String fieldId, int defaultLevel) {
        this.fieldId = fieldId;
        this.defaultLevel = clamp(defaultLevel);
        this.level = this.defaultLevel;
    }

    public void addSetting(SettingsPage page, String keyBase) {
        page.intSetting(fieldId, keyBase, defaultLevel, MIN_LEVEL, MAX_LEVEL);
    }

    public void reload() {
        level = clamp(ModSettings.intOr(fieldId, defaultLevel));
    }

    public int level() {
        return level;
    }

    public boolean reachedBy(SectorAPI sector) {
        MutableCharacterStatsAPI playerStats = sector == null ? null : sector.getPlayerStats();
        return playerStats != null && playerStats.getLevel() >= level;
    }

    private static int clamp(int level) {
        return Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level));
    }
}
