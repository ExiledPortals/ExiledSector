package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import exiledsector.domain.DomainSwitch;
import exiledsector.items.drop.LevelGateSetting;
import exiledsector.ui.ExiledSectorSettings;
import exiledsector.ui.SettingsPage;

public final class UnlockedItemsSettings {

    public static final String ENABLED_FIELD_ID = "exiledSector_unlockedItemsEnabled";
    public static final boolean DEFAULT_ENABLED = true;
    public static final String DROP_LEVEL_FIELD_ID = "exiledSector_unlockedItemDropLevel";
    public static final int DEFAULT_DROP_LEVEL = 1;
    public static final DomainSwitch SWITCH = new DomainSwitch(ENABLED_FIELD_ID, DEFAULT_ENABLED, UnlockedItems::rebuildOwned);
    public static final LevelGateSetting DROP_LEVEL = new LevelGateSetting(DROP_LEVEL_FIELD_ID, DEFAULT_DROP_LEVEL);

    private UnlockedItemsSettings() {
    }

    public static void register() {
        String itemsTab = ExiledSectorSettings.itemsTab();
        SWITCH.addSettings("exiledSector_unlockedItemsHeader", "settings.unlockedItems.header", "settings.unlockedItems.enabled.name",
                "settings.unlockedItems.enabled.tooltip", itemsTab);
        DROP_LEVEL.addSetting(new SettingsPage(itemsTab), "settings.unlockedItems.dropLevel");
    }

    public static void reload() {
        SWITCH.reload();
        DROP_LEVEL.reload();
    }

    public static boolean enabled() {
        return SWITCH.on();
    }

    public static boolean dropsOpen(SectorAPI sector) {
        MutableCharacterStatsAPI playerStats = sector == null ? null : sector.getPlayerStats();
        return playerStats != null && dropsOpen(playerStats.getLevel());
    }

    public static boolean dropsOpen(int playerLevel) {
        return enabled() && playerLevel >= DROP_LEVEL.level();
    }
}
