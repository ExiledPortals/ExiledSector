package exiledsector.items.subroutine;

import exiledsector.items.drop.LevelGateSetting;

public final class UniqueSubroutinesSetting {

    public static final String UNLOCK_LEVEL_FIELD_ID = "exiledSector_uniqueSubroutinesUnlockLevel";
    public static final int DEFAULT_UNLOCK_LEVEL = 15;
    public static final LevelGateSetting UNLOCK_LEVEL = new LevelGateSetting(UNLOCK_LEVEL_FIELD_ID, DEFAULT_UNLOCK_LEVEL);

    private UniqueSubroutinesSetting() {
    }

    public static void reloadSettings() {
        UNLOCK_LEVEL.reload();
    }

    public static int unlockLevel() {
        return UNLOCK_LEVEL.level();
    }
}
