package exiledsector.items.crafting.material;

import exiledsector.ModSettings;

public final class ArachnophobiaMode {

    public static final String FIELD_ID = "exiledSector_arachnophobiaMode";
    public static final boolean DEFAULT_ENABLED = false;
    static final String ICON_FOLDER = "graphics/exiledSector/items/crafting/arachnophobia/";

    private static volatile boolean enabled = DEFAULT_ENABLED;

    private ArachnophobiaMode() {
    }

    public static void reloadSettings() {
        enabled = ModSettings.booleanOr(FIELD_ID, DEFAULT_ENABLED);
    }

    public static String iconPath(String itemId, String spiderIconPath) {
        if (!enabled || spiderIconPath == null || Nanoswarm.byItemId(itemId) == null) {
            return spiderIconPath;
        }
        return ICON_FOLDER + spiderIconPath.substring(spiderIconPath.lastIndexOf('/') + 1);
    }

    public static void setEnabledForTests(boolean testEnabled) {
        enabled = testEnabled;
    }
}
